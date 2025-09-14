package ap.todo.client;

public class ClientMain {
    public static void main(String[] args) throws Exception {
        TcpClient tcp = new TcpClient("127.0.0.3", 9090);
        UdpListener udp = new UdpListener(0, msg -> System.out.println("[PUSH] " + msg));
        CliLoop cli = new CliLoop(tcp, udp);
        cli.run();
    }
}
