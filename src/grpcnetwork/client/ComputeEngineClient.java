package grpcnetwork.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import com.google.protobuf.ByteString;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;

import grpcnetwork.JobResponseCode;
import grpcnetwork.ComputeEngineServiceGrpc;
import grpcnetwork.InputSource;
import grpcnetwork.IntegerList;
import grpcnetwork.OutputDestination;
import grpcnetwork.Delimiters;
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

        try (Scanner scanner = new Scanner(System.in)) {

            // Create a blocking stub to submit job requests
            ComputeEngineServiceGrpc.ComputeEngineServiceBlockingStub stub =
                    ComputeEngineServiceGrpc.newBlockingStub(channel);

            System.out.println("Welcome to the Compute Engine");

            // Collect the job information from the user
            InputSource input = getInputSource(scanner);
            OutputDestination output = getOutputDestination(scanner);
            Delimiters delimiters = getDelimiters(scanner);

            // Construct the Protobuf job request
            JobRequest request = JobRequest.newBuilder()
                    .setInputSource(input)
                    .setOutputDestination(output)
                    .setDelimiters(delimiters)
                    .build();

         // Submit the job to the compute engine server
            System.out.println("Submitting job to the compute engine...");

            JobResponse response = stub.runJob(request);

            // Display the completion status of the job
            displayJobResponse(response, output);

        } catch (IOException | IllegalArgumentException e) {

            System.out.println("Unable to create job request: "
                    + e.getMessage());

        } catch (StatusRuntimeException e) {

            // Handle communication failures between the client and server
            System.out.println("Unable to communicate with the compute engine.");
            System.out.println("gRPC status: " + e.getStatus().getCode());

        } finally {

            // Close the communication channel regardless of the job status
            channel.shutdown();
        }
    }

    // Determine which input source the user wants to use
    private static InputSource getInputSource(Scanner scanner)
            throws IOException {

        System.out.println("Select an input source:");
        System.out.println("1. Upload a file");
        System.out.println("2. Manually enter integers");
        System.out.print("Selection: ");

        String selection = scanner.nextLine().trim();

        if (selection.equals("1")) {
            return getFileInput(scanner);

        } else if (selection.equals("2")) {
            return getIntegerInput(scanner);

        } else {
            throw new IllegalArgumentException(
                    "Invalid input source selection");
        }
    }

    // Read the contents of the user-specified input file
    private static InputSource getFileInput(Scanner scanner)
            throws IOException {

        System.out.print("Enter input file path: ");
        String inputPath = scanner.nextLine().trim();
        
        if (inputPath.isEmpty()) {
        	throw new IllegalArgumentException("Input file path cannot be empty");
        }
        		
        Path path = Path.of(inputPath);
        
        if (!Files.isRegularFile(path)) {
        	throw new IllegalArgumentException("Input file does not exist or is not a regular file");
        }

        byte[] fileContent = Files.readAllBytes(path);
        
        if (fileContent.length == 0) {
        	throw new IllegalArgumentException("Input file cannot be empty");
        }
        
        // Wrap the file contents in a Protobuf input source
        return InputSource.newBuilder()
                .setFileContent(ByteString.copyFrom(fileContent))
                .build();
    }

    // Collect the integers manually entered by the user
    private static InputSource getIntegerInput(Scanner scanner) {

        System.out.print("Enter integers separated by commas: ");
        String input = scanner.nextLine();
        
        if (input.isBlank()) {
        	throw new IllegalArgumentException("At least one integer must be entered");
        }
        
        String[] numbers = input.split(",", -1);

        IntegerList.Builder integers = IntegerList.newBuilder();

        // Convert each entered value into an integer
        for (String num : numbers) {
            try {
            	integers.addIntegers(Integer.parseInt(num.trim()));
            } catch (NumberFormatException e) {
            	throw new IllegalArgumentException("Invalid Integers:" + num, e);
            }
        }

        return InputSource.newBuilder()
                .setIntegerList(integers.build())
                .build();
    }

    // Collect the user-specified output file destination
	private static OutputDestination getOutputDestination(Scanner scanner) {

        System.out.print("Enter output file path: ");
        String outputPath = scanner.nextLine().trim();

        if (outputPath.isEmpty()) {
        	throw new IllegalArgumentException("Output file path cannot be empty");
        }
        
        return OutputDestination.newBuilder()
                .setFilePath(outputPath)
                .build();
    }

    // Collect the optional output delimiter
    private static Delimiters getDelimiters(Scanner scanner) {

        System.out.print(
                "Enter output delimiter (press Enter for default): ");

        String delimiter = scanner.nextLine();

        Delimiters.Builder delimiters = Delimiters.newBuilder();

        // Leave the field unset if no delimiter is specified
        if (!delimiter.isEmpty()) {
            delimiters.setFieldDelimiter(delimiter);
        }

        return delimiters.build();
    }
    
    // Display whether the submitted job completed successfully
    private static void displayJobResponse(JobResponse response, OutputDestination output) {
    	
    	JobResponseCode responseCode = response.getResponseCode();
    	
    	if (responseCode == JobResponseCode.SUCCESS) {

    		System.out.println("Job completed successfully.");
    		System.out.println("Results written to: " + output.getFilePath());

    	} else if (responseCode == JobResponseCode.INVALID_INPUT) {
    		System.out.println("Job failed: Invalid input.");
    		
		} else if (responseCode == JobResponseCode.FAILURE) {
    		System.out.println("Job failed during execution.");

    	} else {
    		System.out.println("Job status: " + responseCode);
    	}
	}
}