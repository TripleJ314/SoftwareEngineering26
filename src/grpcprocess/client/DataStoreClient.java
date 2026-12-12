package grpcprocess.client;

import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import com.google.protobuf.ByteString;

import grpcprocess.DataStoreServiceGrpc;
import grpcprocess.ReadRequest;
import grpcprocess.ReadResponse;
import grpcprocess.WriteRequest;
import grpcprocess.WriteResponse;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import networkapi.Delimiters;

import processapi.DataStoreApi;
import processapi.DataInputSource;
import processapi.DataOutputDestination;
import processapi.FileInput;
import processapi.FileOutput;
import processapi.IntegerData;
import processapi.ListIntegerData;

public class DataStoreClient implements DataStoreApi {

	private final ManagedChannel channel;
	private final DataStoreServiceGrpc.DataStoreServiceBlockingStub stub;

	public DataStoreClient(String host, int port) {

    	// Establish communication with the remote data storage server
    	channel = ManagedChannelBuilder
        		.forAddress(host, port)
                .usePlaintext()
                .build();

        stub = DataStoreServiceGrpc.newBlockingStub(channel);
	}

	@Override
	public IntegerData read(DataInputSource input) {

    	// Validate the input source
    	if (!(input instanceof FileInput)) {
        	return null;
        }

        FileInput fileInput = (FileInput) input;

        if (fileInput.getPath() == null) {
        	return null;
        }

        try {
        	// Retrieve the file contents to send to the remote server
        	byte[] fileContent = Files.readAllBytes(fileInput.getPath());

            // Convert the input source into a Protobuf request
            ReadRequest request = ReadRequest.newBuilder()
            		.setFileContent(ByteString.copyFrom(fileContent))
                    .build();

            // Send the read request to the data storage server
            ReadResponse response = stub
            		.withDeadlineAfter(30, TimeUnit.SECONDS)
                    .read(request);

            // Return null if the remote read operation failed
            if (!response.getSuccess()) {
            	return null;
            }

            // Convert the Protobuf response into a Process API type
            return new ListIntegerData(response.getIntegersList());

        } catch (IOException | RuntimeException e) {
        	return null;
        }
	}

	@Override
	public boolean write(IntegerData data, DataOutputDestination output, Delimiters delimiter) {
    	// Validate the data and output destination
    	if (!(output instanceof FileOutput) || data == null || delimiter == null) {

        	return false;
        }

        FileOutput fileOutput = (FileOutput) output;
        
        try {
        	if (fileOutput.getPath() == null || data.getIntegers() == null || delimiter.getFieldDelimiter() == null) {
            	return false;
            }

            // Convert the Process API types into a Protobuf request
            WriteRequest request = WriteRequest.newBuilder()
            		.addAllIntegers(data.getIntegers())
                    .setFilePath(fileOutput.getPath().toString())
                    .setFieldDelimiter(delimiter.getFieldDelimiter())
                    .build();
	
            // Send the write request to the data storage server
            WriteResponse response = stub
            		.withDeadlineAfter(30, TimeUnit.SECONDS)
                    .write(request);

            // Return the status of the remote write operation
            return response.getSuccess();
            
        } catch (RuntimeException e) {
        	return false;
        }
	}
	// Close communication with the data storage server
	public void shutDown() {
    	channel.shutdown();
	}
}