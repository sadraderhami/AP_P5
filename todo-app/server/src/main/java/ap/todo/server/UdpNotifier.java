package ap.todo.server;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class UdpNotifier {
    private final DatagramSocket socket;
    private final int port;
    private final ConcurrentMap<String, Set<SocketAddress>> subs = new ConcurrentHashMap<>();

    public UdpNotifier() throws Exception {
        this.socket = new DatagramSocket(); // for sending
        this.port = socket.getLocalPort();
    }

    public int port() {
        return port;
    }

    //    public void subscribe(String boardId, SocketAddress addr){
//        subs.computeIfAbsent(boardId, k -> ConcurrentHashMap.newKeySet()).add(addr);
//    }
    public void subscribe(String boardId, SocketAddress addr) {
        Set<SocketAddress> set = subs.get(boardId);
        if (set == null) {
            set = ConcurrentHashMap.newKeySet();
            Set<SocketAddress> prev = subs.putIfAbsent(boardId, set);
            if (prev != null) {
                set = prev;
            }
        }
        set.add(addr);
        System.out.println("[UDP] subscribed " + addr + " to " + boardId);
    }

    public void unsubscribeAll(SocketAddress addr) {
        subs.values().forEach(s -> s.remove(addr));
    }

    public void notifyBoard(String boardId, String json) {
        byte[] buf = json.getBytes(StandardCharsets.UTF_8);
        Set<SocketAddress> targets = subs.getOrDefault(boardId, Set.of());
        for (SocketAddress a : targets) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length, (InetSocketAddress) a);
                socket.send(p);
            } catch (Exception e) {
                System.out.println("[UDP] send failed to " + a + ": " + e);
            }
        }
        System.out.println("[UDP] sent to " + targets.size() + " subscriber(s) of " + boardId + ": " + json);

    }
}
