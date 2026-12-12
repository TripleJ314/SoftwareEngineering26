package grpcprocess.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import grpcprocess.DataStoreServiceGrpc;
import grpcprocess.ReadRequest;
import grpcprocess.ReadResponse;
import grpcprocess.WriteRequest;
import grpcprocess.WriteResponse;

import io.grpc.stub.StreamObserver;

import networkapi.DelimitersImpl;

import processapi.DataStoreApi;
import processapi.FileInput;
import processapi.FileOutput;
import processapi.IntegerData;
import processapi.ListIntegerData;

public class DataStoreServiceImpl extends DataStoreServiceGrpc.DataStoreServiceImplBase {

	private final DataStoreApi dataStore;

	public DataStoreServiceImpl(DataStoreApi dataStore) {
		this.dataStore = dataStore;
	}

	// Receive a read request from the compute engine
	@Override
	public void read(ReadRequest request,
			StreamObserver<ReadResponse> responseObserver) {

		Path tempInput = null;

		ReadResponse.Builder response = ReadResponse.newBuilder();

		try {

			// Create a temporary input file on the data storage server
			tempInput = Files.createTempFile("datastore-input-", ".txt");

			// Write the received file contents to the temporary file
			Files.write(tempInput,
					request.getFileContent().toByteArray());

			// Convert the Protobuf request into an existing Process API type
			FileInput input = new FileInput(tempInput);

			// Delegate the read operation to the data storage component
			IntegerData data = dataStore.read(input);

			if (data != null && data.getIntegers() != null) {
				response.addAllIntegers(data.getIntegers());
				response.setSuccess(true);

			} else {
                response.setSuccess(false);
			}

		} catch (IOException | RuntimeException e) {
			response.clearIntegers();
			response.setSuccess(false);

		} finally {
			// Remove the temporary file after the read operation
			if (tempInput != null) {
				try {
					Files.deleteIfExists(tempInput);

				} catch (IOException e) {
					System.err.println("Unable to delete temporary input file");
				}
			}
		}

		// Return the read results to the compute engine
		responseObserver.onNext(response.build());
		responseObserver.onCompleted();
	}

	// Receive a write request from the compute engine
	@Override
	public void write(WriteRequest request, StreamObserver<WriteResponse> responseObserver) {
		boolean success = false;

		try {
			if (!request.getFilePath().isBlank()) {
				// Convert the received integers into a Process API type
				IntegerData data = new ListIntegerData(
						request.getIntegersList());

				// Construct the user-specified output destination
				FileOutput output = new FileOutput(
						Path.of(request.getFilePath()));

				// Use the default delimiter if none was specified
				String fieldDelimiter = null;

				if (request.hasFieldDelimiter()) {
					fieldDelimiter = request.getFieldDelimiter();
				}

				DelimitersImpl delimiters = new DelimitersImpl(fieldDelimiter);

				// Delegate the write operation to the data storage component
				success = dataStore.write(data, output, delimiters);
			}
		} catch (RuntimeException e) {
			success = false;
		}

		// Return the status of the write operation
		WriteResponse response = WriteResponse.newBuilder()
				.setSuccess(success)
				.build();

		responseObserver.onNext(response);
		responseObserver.onCompleted();
	}
}