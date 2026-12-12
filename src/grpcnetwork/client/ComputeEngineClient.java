package grpcnetwork.client;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import grpcnetwork.ComputeEngineServiceGrpc;
import grpcnetwork.InputSource;
import grpcnetwork.IntegerList;
import grpcnetwork.OutputDestination;
import grpcnetwork.JobRequest;
import grpcnetwork.JobResponse;

public class ComputeEngineClient {

    private static final String HOST = "127.0.0.1";
    private static final int PORT = 50051;

    public static void main(String[] args) {

        // Create a communication channel to the compute engine server
        ManagedChannel channel = ManagedChannelBuilder
                .forAddress(HOST, PORT)
                .usePlaintext()
                .build();

        try {

            // Create a blocking stub to submit requests to the server
            ComputeEngineServiceGrpc.ComputeEngineServiceBlockingStub stub =
                    ComputeEngineServiceGrpc.newBlockingStub(channel);

            // Create a temporary list of integers for testing
            IntegerList integers = IntegerList.newBuilder()
                    .addIntegers(10)
                    .addIntegers(15)
                    .addIntegers(25)
                    .build();

            // Specify the input source
            InputSource input = InputSource.newBuilder()
                    .setIntegerList(integers)
                    .build();

            // Specify the output destination
            OutputDestination output = OutputDestination.newBuilder()
                    .setFilePath("ClientTestOutput.txt")
                    .build();

            // Construct the Protobuf job request
            JobRequest request = JobRequest.newBuilder()
                    .setInputSource(input)
                    .setOutputDestination(output)
                    .build();

            // Submit the job to the compute engine server
            JobResponse response = stub.runJob(request);

            // Display the response returned by the server
            System.out.println("Job response: "
                    + response.getResponseCode());

        } finally {

            // Close the communication channel
            channel.shutdown();
        }
    }
}