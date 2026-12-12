package grpcnetwork.server;

import java.io.IOException;
import java.net.InetSocketAddress;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;

import grpcprocess.client.DataStoreClient;

import emptyimplements.ComputeProcessApiImpl;
import emptyimplements.MultiThreadedComputeEngineApiImpl;

import processapi.DataStoreApi;
import conceptualapi.ComputeProcessApi;
import jobhandler.JobHandler;

public class ComputeEngineServer {

    private static final int PORT = 50051;

    public static void main(String[] args)
            throws IOException, InterruptedException {

        // Initialize the data storage component
        DataStoreClient dataStore = new DataStoreClient("127.0.0.1", 50052);

        // Initialize the computation component
        ComputeProcessApi computeProcess =
                new ComputeProcessApiImpl();

        // Initialize the coordination component
        JobHandler job = new JobHandler(dataStore, computeProcess);

        // Initialize the multithreaded compute engine
        MultiThreadedComputeEngineApiImpl computeEngine =
                new MultiThreadedComputeEngineApiImpl(job);

        // Initialize the gRPC service with the compute engine
        ComputeEngineServiceImpl service =
                new ComputeEngineServiceImpl(computeEngine);

        // Configure the gRPC server for local connections
        Server server = NettyServerBuilder
                .forAddress(new InetSocketAddress("127.0.0.1", PORT))
                .addService(service)
                .build();

        // Shut down the server and worker threads when exiting
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            server.shutdown();
            computeEngine.shutDown();
        }));

        try {
            // Start the gRPC server
            server.start();

            System.out.println(
                    "Compute Engine Server started on port " + PORT);

            // Keep the server running to receive client requests
            server.awaitTermination();

        } finally {
            server.shutdown();
            computeEngine.shutDown();
            dataStore.shutDown();
        }
    }
}