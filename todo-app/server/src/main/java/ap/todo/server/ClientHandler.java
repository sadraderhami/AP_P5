package ap.todo.server;

import com.google.gson.Gson;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final ProtocolRouter router;

    public ClientHandler(Socket socket, ProtocolRouter router) {
        this.socket = socket;
        this.router = router;
    }

    @Override
    public void run() {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true)) {

            String line;
            while ((line = in.readLine()) != null) {
                String resp = router.handle(line, socket);
                out.println(resp);
            }
        } catch (Exception e) {
            // log and close
        } finally {
            try { socket.close(); } catch (Exception ignore) {}
        }
    }
}
