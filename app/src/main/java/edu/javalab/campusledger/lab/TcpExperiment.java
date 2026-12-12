package edu.javalab.campusledger.lab;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ExecutionException;

public final class TcpExperiment {
    private static final int TIMEOUT_MS = 3000;

    private TcpExperiment() { }

    public static String send(String message) throws IOException, InterruptedException, ExecutionException {
        InetAddress local = InetAddress.getByName("127.0.0.1");
        try (ServerSocket server = new ServerSocket(0, 1, local)) {
            server.setSoTimeout(TIMEOUT_MS);
            FutureTask<Void> reply = new FutureTask<>(() -> {
                try (Socket peer = server.accept()) {
                    peer.setSoTimeout(TIMEOUT_MS);
                    DataInputStream incoming = new DataInputStream(peer.getInputStream());
                    DataOutputStream outgoing = new DataOutputStream(peer.getOutputStream());
                    outgoing.writeUTF("Received: " + incoming.readUTF());
                    outgoing.flush();
                }
                return null;
            });
            new Thread(reply, "tcp-server").start();
            try (Socket client = new Socket()) {
                client.connect(new InetSocketAddress(local, server.getLocalPort()), TIMEOUT_MS);
                client.setSoTimeout(TIMEOUT_MS);
                DataOutputStream outgoing = new DataOutputStream(client.getOutputStream());
                DataInputStream incoming = new DataInputStream(client.getInputStream());
                outgoing.writeUTF(message);
                outgoing.flush();
                String response = incoming.readUTF();
                reply.get();
                return response;
            }
        }
    }
}
