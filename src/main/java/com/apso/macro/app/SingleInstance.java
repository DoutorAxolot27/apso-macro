package com.apso.macro.app;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;

/**
 * Garante um único APSO Macro rodando no PC (dois leriam o MacroPad e executariam cada macro duas
 * vezes). O segundo só pede ao primeiro para mostrar a janela e sai. A conversa é só em 127.0.0.1.
 */
public final class SingleInstance implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(SingleInstance.class.getName());
    private static final String SHOW = "APSO-MACRO-SHOW";

    private final FileChannel channel;
    private final FileLock lock;
    private final ServerSocket server;

    private SingleInstance(FileChannel channel, FileLock lock, ServerSocket server) {
        this.channel = channel;
        this.lock = lock;
        this.server = server;
    }

    /**
     * Tenta ser a instância principal.
     *
     * @return a instância, ou null se outra já está rodando (ela foi avisada para aparecer)
     */
    public static SingleInstance acquire(Path dir, Runnable onShowRequest) throws IOException {
        Files.createDirectories(dir);
        Path lockFile = dir.resolve("instance.lock");
        Path portFile = dir.resolve("instance.port");
        FileChannel ch = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock lock;
        try {
            lock = ch.tryLock();
        } catch (IOException e) {
            lock = null;
        }
        if (lock == null) {
            ch.close();
            askToShow(portFile);
            return null;
        }
        ServerSocket server = new ServerSocket(0, 4, InetAddress.getLoopbackAddress());
        Files.writeString(portFile, String.valueOf(server.getLocalPort()), StandardCharsets.US_ASCII);
        SingleInstance si = new SingleInstance(ch, lock, server);
        Thread t = new Thread(() -> si.listen(onShowRequest), "apso-macro-instance");
        t.setDaemon(true);
        t.start();
        return si;
    }

    private void listen(Runnable onShowRequest) {
        while (!server.isClosed()) {
            try (Socket s = server.accept()) {
                s.setSoTimeout(2000);
                BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
                String line = r.readLine();
                if (SHOW.equals(line)) {
                    onShowRequest.run();
                }
            } catch (IOException e) {
                if (!server.isClosed()) {
                    LOG.fine("Pedido de outra instância falhou: " + e.getMessage());
                }
            }
        }
    }

    private static void askToShow(Path portFile) {
        try {
            int port = Integer.parseInt(Files.readString(portFile, StandardCharsets.US_ASCII).strip());
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
                OutputStream out = s.getOutputStream();
                out.write((SHOW + "\n").getBytes(StandardCharsets.US_ASCII));
                out.flush();
            }
        } catch (IOException | RuntimeException e) {
            LOG.warning("Outra instância está aberta, mas não respondeu: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        try {
            server.close();
        } catch (IOException ignored) {
            // fechando
        }
        try {
            lock.release();
            channel.close();
        } catch (IOException ignored) {
            // fechando
        }
    }
}
