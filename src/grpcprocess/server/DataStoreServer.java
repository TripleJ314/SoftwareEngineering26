package grpcprocess.server;

import java.io.IOException;
import java.net.InetSocketAddress;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;

import emptyimplements.DataStoreApiImpl;
import processapi.DataStoreApi;

public class DataStoreServer {

	private static final int PORT = 50052;

	public static void main(String[] args)
			throws IOException, InterruptedException {

		// Create the existing data storage implementation
		DataStoreApi dataStore = new DataStoreApiImpl();

		// Connect the data storage implementation to the gRPC service
		DataStoreServiceImpl service = new DataStoreServiceImpl(dataStore);

		// Create the independent data storage server
		Server server = NettyServerBuilder
				.forAddress(new InetSocketAddress("127.0.0.1", PORT))
				.addService(service)
				.build();

		// Shut down the server when the Java process terminates
		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			server.shutdown();
		}));

		try {
			// Start the data storage server
			server.start();

			System.out.println("Data Storage Server started on port " + PORT);

			// Keep the server running to receive requests
			server.awaitTermination();
		} finally {
			server.shutdown();
		}
	}
}