package grpctests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import io.grpc.Server;
import io.grpc.ManagedChannel;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.inprocess.InProcessChannelBuilder;

import grpcnetwork.ComputeEngineServiceGrpc;
import grpcnetwork.InputSource;
import grpcnetwork.IntegerList;
import grpcnetwork.OutputDestination;
import grpcnetwork.JobRequest;
import grpcnetwork.JobResponse;
import grpcnetwork.JobResponseCode;
import grpcnetwork.server.ComputeEngineServiceImpl;

import networkapi.ComputeEngineApi;

public class TestComputeEngineService {

    private Server server;
    private ManagedChannel channel;
    private ComputeEngineApi computeEngine;

    private ComputeEngineServiceGrpc.ComputeEngineServiceBlockingStub stub;

    @BeforeEach
    public void setUp() throws Exception {

        // Mock the existing compute engine to isolate the gRPC service
        computeEngine = mock(ComputeEngineApi.class);

        // Generate a unique name for the in-process server
        String serverName = InProcessServerBuilder.generateName();

        // Initialize and start the test server
        server = InProcessServerBuilder
                .forName(serverName)
                .directExecutor()
                .addService(new ComputeEngineServiceImpl(computeEngine))
                .build()
                .start();

        // Create a channel connecting the client to the test server
        channel = InProcessChannelBuilder
                .forName(serverName)
                .directExecutor()
                .build();

        // Create the client stub used to send requests
        stub = ComputeEngineServiceGrpc.newBlockingStub(channel);
    }

    @Test
    public void testRunJob() {

        // Mock the response returned by the existing compute engine
        networkapi.JobResponse mockResponse =
                mock(networkapi.JobResponse.class);

        when(computeEngine.runJob(any(networkapi.JobRequest.class)))
                .thenReturn(mockResponse);

        when(mockResponse.getResponseCode(
                any(networkapi.JobRequest.class)))
                .thenReturn(networkapi.JobResponseCode.SUCCESS);

        // Create a list of integers to send to the server
        IntegerList integers = IntegerList.newBuilder()
                .addIntegers(10)
                .addIntegers(15)
                .addIntegers(25)
                .build();

        // Create the Protobuf job request
        JobRequest request = JobRequest.newBuilder()
                .setInputSource(InputSource.newBuilder()
                        .setIntegerList(integers)
                        .build())
                .setOutputDestination(OutputDestination.newBuilder()
                        .setFilePath("TestOutput.txt")
                        .build())
                .build();

        // Send the request through the gRPC client stub
        JobResponse response = stub.runJob(request);

        // Verify the response returned through gRPC
        assertEquals(JobResponseCode.SUCCESS,
                response.getResponseCode());

        // Verify the service delegated the job to the compute engine
        verify(computeEngine, times(1))
                .runJob(any(networkapi.JobRequest.class));
    }

    @Test
    public void testInvalidRequest() {

        // Create a request without an input or output source
        JobRequest request = JobRequest.newBuilder().build();

        // Send the invalid request to the server
        JobResponse response = stub.runJob(request);

        // Verify that the server rejects the invalid request
        assertEquals(JobResponseCode.INVALID_INPUT,
                response.getResponseCode());

        // Verify that an invalid job is not executed
        verifyNoInteractions(computeEngine);
    }

    @AfterEach
    public void tearDown() {

        // Shut down the client channel and test server
        if (channel != null) {
            channel.shutdownNow();
        }

        if (server != null) {
            server.shutdownNow();
        }
    }
}