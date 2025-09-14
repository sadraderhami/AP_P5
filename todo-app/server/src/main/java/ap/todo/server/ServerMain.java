package ap.todo.server;

import ap.todo.server.repo.BoardFileRepo;
import ap.todo.server.repo.TaskFileRepo;
import ap.todo.server.repo.UserFileRepo;
import ap.todo.server.service.BoardService;
import ap.todo.server.service.TaskService;
import ap.todo.server.service.UserService;

import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ServerMain {
    public static void main(String[] args) throws Exception {
        int tcpPort = 9090;
        ExecutorService pool = Executors.newFixedThreadPool(64);
        UdpNotifier udp = new UdpNotifier();

        var repo = new UserFileRepo("data/users.json");      // ← file path
        var userService = new UserService(repo);

        var repo2 = new BoardFileRepo("data/boards.json");
        var boardService = new BoardService(repo2);

        var taskRepo = new TaskFileRepo("data/tasks.json");
        var taskService = new TaskService(taskRepo);

        ProtocolRouter router = new ProtocolRouter(udp, userService, boardService, taskService);

        try (ServerSocket server = new ServerSocket(tcpPort)) {
            System.out.println("Server TCP on " + tcpPort + ", UDP sender port " + udp.port());
            while (true) {
                Socket s = server.accept();
                pool.submit(new ClientHandler(s, router));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
