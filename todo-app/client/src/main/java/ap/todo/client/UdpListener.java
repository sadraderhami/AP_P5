package ap.todo.client;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;

public class UdpListener implements AutoCloseable {
    /** Simple callback interface (no java.util.function, no lambdas required) */
    public interface Handler {
        void onMsg(String msg);
    }

    private final DatagramSocket socket;
    private volatile boolean running = true;

    public UdpListener(int port, Handler handler) throws Exception {
        socket = new DatagramSocket(port);
        Thread t = new Thread(() -> {
            byte[] buf = new byte[2048];
            while (running && !socket.isClosed()) {
                try {
                    DatagramPacket p = new DatagramPacket(buf, buf.length);
                    socket.receive(p);
                    String s = new String(p.getData(), 0, p.getLength(), StandardCharsets.UTF_8);
                    if (handler != null) handler.onMsg(s);
                } catch (Exception e) {
                    break; // socket closed or error → exit loop
                }
            }
        }, "udp-listener");
        t.setDaemon(true);
        t.start();
    }

    public int port() { return socket.getLocalPort(); }

    @Override
    public void close() {
        running = false;
        socket.close();
    }
}
