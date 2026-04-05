package org.example;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import org.example.service.KvService;

public class App {
    public static void main(String[] args) throws Exception {
        Server server = ServerBuilder.forPort(8080)
                .addService(new KvService())
                .build();

        server.start();

        System.out.println("gRPC server started on port 8080");

        server.awaitTermination();
    }
}