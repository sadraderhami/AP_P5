package ap.todo.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class TcpClient implements AutoCloseable {
    private final BufferedReader in;
    private final PrintWriter out;
    private final BlockingQueue<String> inbox = new LinkedBlockingQueue<>();

    public TcpClient(String host, int port) throws Exception {
        Socket s = new Socket(host, port);
        in = new BufferedReader(new InputStreamReader(s.getInputStream()));
        out= new PrintWriter(new OutputStreamWriter(s.getOutputStream()), true);
        new Thread(() -> {
            try {
                String line;
                while ((line = in.readLine()) != null) inbox.offer(line);
            } catch (Exception ignore){}
        }, "tcp-listener").start();
    }
    public void send(String json){ out.println(json); }
    public String take() throws InterruptedException { return inbox.take(); }
    @Override public void close(){ /* noop */ }
}
