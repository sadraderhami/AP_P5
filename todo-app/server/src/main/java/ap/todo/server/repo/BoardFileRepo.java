package ap.todo.server.repo;

import ap.todo.server.model.Board;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/** File-backed repository for boards (JSON array), thread-safe via RW lock. */
public class BoardFileRepo {
    private final Path file;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    // Gson that understands java.time.Instant
    private final Gson gson = new GsonBuilder()
            .registerTypeAdapter(Instant.class,
                    (com.google.gson.JsonSerializer<Instant>) (src, t, ctx) ->
                            new com.google.gson.JsonPrimitive(src.toString()))
            .registerTypeAdapter(Instant.class,
                    (com.google.gson.JsonDeserializer<Instant>) (json, t, ctx) ->
                            Instant.parse(json.getAsString()))
            .create();

    private static final Type LIST_TYPE = new TypeToken<List<Board>>() {}.getType();

    public BoardFileRepo(String filePath) throws IOException {
        this.file = Paths.get(filePath);
        if (!Files.exists(file)) {
            Files.createDirectories(file.getParent() != null ? file.getParent() : file.toAbsolutePath().getParent());
            Files.writeString(file, "[]", StandardCharsets.UTF_8, StandardOpenOption.CREATE);
        }
    }

    /** Find a board by id or return null. */
    public Board findById(String id) {
        lock.readLock().lock();
        try {
            for (Board b : readAll()) {
                if (Objects.equals(b.id, id)) return b;
            }
            return null;
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Return all boards. */
    public List<Board> findAll() {
        lock.readLock().lock();
        try {
            return readAll();
        } finally {
            lock.readLock().unlock();
        }
    }

    /** Insert a new board (no duplicate id check). */
    public void save(Board b) {
        lock.writeLock().lock();
        try {
            List<Board> boards = readAll();
            boards.add(b);
            writeAll(boards);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /** Replace an existing board (by id). Returns true if replaced. */
    public boolean replace(Board updated) {
        lock.writeLock().lock();
        try {
            List<Board> boards = readAll();
            for (int i = 0; i < boards.size(); i++) {
                if (Objects.equals(boards.get(i).id, updated.id)) {
                    boards.set(i, updated);
                    writeAll(boards);
                    return true;
                }
            }
            return false;
        } finally {
            lock.writeLock().unlock();
        }
    }

    /* ------------------ I/O helpers ------------------ */

    private List<Board> readAll() {
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            List<Board> list = gson.fromJson(json, LIST_TYPE);
            return (list != null) ? list : new ArrayList<>();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void writeAll(List<Board> boards) {
        try {
            // atomic-ish write using temp file then move
            Path tmp = file.resolveSibling(file.getFileName().toString() + ".tmp");
            String json = gson.toJson(boards, LIST_TYPE);
            Files.writeString(tmp, json, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
