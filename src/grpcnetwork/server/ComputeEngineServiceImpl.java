package grpcnetwork.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import grpcnetwork.ComputeEngineServiceGrpc;
import io.grpc.stub.StreamObserver;

import networkapi.ComputeEngineApi;
import networkapi.DelimitersImpl;
import networkapi.JobRequest;
import networkapi.JobResponse;
import networkapi.JobResponseCode;

import processapi.FileInput;
import processapi.FileOutput;

public class ComputeEngineServiceImpl
        extends ComputeEngineServiceGrpc.ComputeEngineServiceImplBase {

    private final ComputeEngineApi computeEngine;

    // Initializes the gRPC service with the existing compute engine
    public ComputeEngineServiceImpl(ComputeEngineApi computeEngine) {
        this.computeEngine = computeEngine;
    }

    @Override
    public void runJob(
            grpcnetwork.JobRequest request,
            StreamObserver<grpcnetwork.JobResponse> responseObserver) {

        Path tempInput = null;
        JobResponseCode responseCode;

        try {
            // Verify the request contains an input and output source
            if (!request.hasInputSource()
                    || !request.hasOutputDestination()
                    || request.getOutputDestination()
                              .getFilePath().isBlank()) {

                responseCode = JobResponseCode.INVALID_INPUT;

            } else {

                // Create a temporary file for the received input
                tempInput = Files.createTempFile("compute-input-", ".txt");

                // Convert the received input into a supported file source
                if (request.getInputSource().hasFileContent()) {

                    // Write the uploaded file contents to the temporary file
                    Files.write(tempInput,
                            request.getInputSource()
                                   .getFileContent().toByteArray());

                } else if (request.getInputSource().hasIntegerList()) {

                    List<String> numbers = new ArrayList<>();

                    // Convert each received integer into a string
                    for (Integer num : request.getInputSource()
                            .getIntegerList().getIntegersList()) {

                        numbers.add(num.toString());
                    }

                    // Write each integer on a separate line
                    Files.write(tempInput, numbers);

                } else {

                    sendResponse(JobResponseCode.INVALID_INPUT,
                            responseObserver);
                    return;
                }

                // Convert Protobuf sources into existing Java API sources
                FileInput input = new FileInput(tempInput);

                FileOutput output = new FileOutput(
                        Path.of(request.getOutputDestination()
                                       .getFilePath()));

                // Use the default delimiter if none was specified
                String fieldDelimiter = null;

                if (request.getDelimiters().hasFieldDelimiter()) {
                    fieldDelimiter = request.getDelimiters()
                                            .getFieldDelimiter();
                }

                DelimitersImpl delimiters =
                        new DelimitersImpl(fieldDelimiter);

                // Create a request supported by the existing Network API
                JobRequest jobRequest =
                        new JobRequest(input, output, delimiters);

                // Execute the job using the existing compute engine
                JobResponse response = computeEngine.runJob(jobRequest);

                // Retrieve the response code from the completed job
                responseCode = response.getResponseCode(jobRequest);
            }

        } catch (IOException | RuntimeException e) {

            // Report failure if the request cannot be processed
            responseCode = JobResponseCode.FAILURE;

        } finally {

            // Remove the temporary input file after the job finishes
            if (tempInput != null) {
                try {
                    Files.deleteIfExists(tempInput);
                } catch (IOException e) {
                    System.err.println("Unable to delete temporary input file");
                }
            }
        }

        // Return the job response to the frontend client
        sendResponse(responseCode, responseObserver);
    }

    // Converts the existing response code into a Protobuf response
    private void sendResponse(
            JobResponseCode responseCode,
            StreamObserver<grpcnetwork.JobResponse> responseObserver) {

        grpcnetwork.JobResponse response =
                grpcnetwork.JobResponse.newBuilder()
                    .setResponseCode(
                        grpcnetwork.JobResponseCode.valueOf(
                            responseCode.name()))
                    .build();

        // Send the response to the client
        responseObserver.onNext(response);

        // Indicate that the response is complete
        responseObserver.onCompleted();
    }
}