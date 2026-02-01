package com.mselrod.awsconnect.data

import aws.sdk.kotlin.services.ec2.Ec2Client
import aws.sdk.kotlin.services.ec2.model.DescribeInstanceStatusRequest
import aws.sdk.kotlin.services.ec2.model.DescribeInstancesRequest
import aws.sdk.kotlin.services.ec2.model.InstanceStateName
import aws.sdk.kotlin.services.ec2.model.RebootInstancesRequest
import aws.sdk.kotlin.services.ec2.model.StartInstancesRequest
import aws.sdk.kotlin.services.ec2.model.StopInstancesRequest
import aws.sdk.kotlin.services.ec2.model.SummaryStatus
import aws.smithy.kotlin.runtime.auth.awscredentials.Credentials
import aws.smithy.kotlin.runtime.auth.awscredentials.CredentialsProvider
import aws.smithy.kotlin.runtime.collections.Attributes

data class EC2Instance(
    val instanceId: String,
    val name: String,
    val state: InstanceState,
    val instanceType: String,
    val publicIp: String?
)

enum class InstanceState {
    RUNNING,
    STOPPED,
    PENDING,
    STOPPING,
    SHUTTING_DOWN,
    TERMINATED,
    INITIALIZING,
    UNKNOWN
}

class EC2Service(private val credentials: AwsCredentials) {

    private val credentialsProvider = object : CredentialsProvider {
        override suspend fun resolve(attributes: Attributes): Credentials {
            return Credentials(
                accessKeyId = credentials.accessKeyId,
                secretAccessKey = credentials.secretAccessKey
            )
        }
    }

    private suspend fun <T> withClient(block: suspend (Ec2Client) -> T): T {
        return Ec2Client {
            region = credentials.region
            credentialsProvider = this@EC2Service.credentialsProvider
        }.use { client ->
            block(client)
        }
    }

    suspend fun listInstances(): Result<List<EC2Instance>> {
        return try {
            val instances = withClient { client ->
                val response = client.describeInstances(DescribeInstancesRequest {})
                val instanceList = mutableListOf<EC2Instance>()
                val runningInstanceIds = mutableListOf<String>()

                response.reservations?.forEach { reservation ->
                    reservation.instances?.forEach { instance ->
                        if (instance.state?.name == InstanceStateName.Running) {
                            instance.instanceId?.let { runningInstanceIds.add(it) }
                        }
                    }
                }

                val initializingInstances = mutableSetOf<String>()
                if (runningInstanceIds.isNotEmpty()) {
                    val statusResponse = client.describeInstanceStatus(DescribeInstanceStatusRequest {
                        instanceIds = runningInstanceIds
                    })

                    statusResponse.instanceStatuses?.forEach { status ->
                        val instanceStatus = status.instanceStatus?.status
                        val systemStatus = status.systemStatus?.status

                        if (instanceStatus != SummaryStatus.Ok || systemStatus != SummaryStatus.Ok) {
                            status.instanceId?.let { initializingInstances.add(it) }
                        }
                    }
                }

                response.reservations?.forEach { reservation ->
                    reservation.instances?.forEach { instance ->
                        val name = instance.tags?.find { it.key == "Name" }?.value ?: "Unnamed"
                        val instanceId = instance.instanceId ?: ""

                        val state = when (instance.state?.name) {
                            InstanceStateName.Running -> {
                                if (instanceId in initializingInstances) {
                                    InstanceState.INITIALIZING
                                } else {
                                    InstanceState.RUNNING
                                }
                            }
                            InstanceStateName.Stopped -> InstanceState.STOPPED
                            InstanceStateName.Pending -> InstanceState.PENDING
                            InstanceStateName.Stopping -> InstanceState.STOPPING
                            InstanceStateName.ShuttingDown -> InstanceState.SHUTTING_DOWN
                            InstanceStateName.Terminated -> InstanceState.TERMINATED
                            else -> InstanceState.UNKNOWN
                        }

                        instanceList.add(
                            EC2Instance(
                                instanceId = instanceId,
                                name = name,
                                state = state,
                                instanceType = instance.instanceType?.value ?: "Unknown",
                                publicIp = instance.publicIpAddress
                            )
                        )
                    }
                }
                instanceList
            }
            Result.success(instances)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startInstance(instanceId: String): Result<Unit> {
        return try {
            withClient { client ->
                client.startInstances(StartInstancesRequest {
                    instanceIds = listOf(instanceId)
                })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun stopInstance(instanceId: String): Result<Unit> {
        return try {
            withClient { client ->
                client.stopInstances(StopInstancesRequest {
                    instanceIds = listOf(instanceId)
                })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun rebootInstance(instanceId: String): Result<Unit> {
        return try {
            withClient { client ->
                client.rebootInstances(RebootInstancesRequest {
                    instanceIds = listOf(instanceId)
                })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
