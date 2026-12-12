package grpcnetwork.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Scanner;

import com.google.protobuf.ByteString;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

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
            JobResponse response = stub.runJob(request);

            // Display the response returned by the server
            System.out.println("Job response: "
                    + response.getResponseCode());

        } catch (IOException | IllegalArgumentException e) {

            System.out.println("Unable to create job request: "
                    + e.getMessage());

        } finally {

            // Close the communication channel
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
        Path path = Path.of(scanner.nextLine().trim());

        byte[] fileContent = Files.readAllBytes(path);

        // Wrap the file contents in a Protobuf input source
        return InputSource.newBuilder()
                .setFileContent(ByteString.copyFrom(fileContent))
                .build();
    }

    // Collect the integers manually entered by the user
    private static InputSource getIntegerInput(Scanner scanner) {

        System.out.print("Enter integers separated by commas: ");
        String input = scanner.nextLine();

        String[] numbers = input.split(",", -1);

        IntegerList.Builder integers = IntegerList.newBuilder();

        // Convert each entered value into an integer
        for (String num : numbers) {
            integers.addIntegers(Integer.parseInt(num.trim()));
        }

        return InputSource.newBuilder()
                .setIntegerList(integers.build())
                .build();
    }

    // Collect the user-specified output file destination
    private static OutputDestination getOutputDestination(
            Scanner scanner) {

        System.out.print("Enter output file path: ");
        String outputPath = scanner.nextLine().trim();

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
}