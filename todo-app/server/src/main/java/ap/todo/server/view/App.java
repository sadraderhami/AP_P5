package ap.todo.server.view;

import javax.swing.*;

/** Entry point to preview the Swing "view" package in isolation.
 *  Replace DemoClient with your real networking client that implements ViewClient.
 */
public class App {
    public static void main(String[] args) {
        Ui.initLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            ViewClient client = new DemoClient(); // TODO: replace with real client
            new AppFrame(client).setVisible(true);
        });
    }
}

// --- Demo stub for running the UI standalone (no server) ---
class DemoClient implements ViewClient {
    private String token;

    @Override public Result<String> login(String username, String password) {
        if (username.isBlank() || password.isBlank()) return Result.err("Username/password required");
        this.token = "demo-token";
        return Result.ok(token);
    }

    @Override public Result<String> register(String username, String password) {
        if (username.length() < 3 || password.length() < 4) return Result.err("Too short");
        return Result.ok("registered");
    }

    @Override public Result<BoardVM[]> listBoards(String token) {
        return Result.ok(new BoardVM[]{
                new BoardVM("1", "Personal"),
                new BoardVM("2", "University"),
                new BoardVM("3", "Team Project")
        });
    }

    @Override public Result<BoardVM> createBoard(String token, String name) {
        return Result.ok(new BoardVM(String.valueOf(System.currentTimeMillis()), name));
    }

    @Override public Result<TaskVM[]> listTasks(String token, String boardId) {
        return Result.ok(new TaskVM[]{
                new TaskVM("t1", boardId, "Read paper", "OPEN", "ali", null),
                new TaskVM("t2", boardId, "Implement parser", "IN_PROGRESS", "ali", null)
        });
    }

    @Override public Result<TaskVM> addTask(String token, String boardId, String title) {
        return Result.ok(new TaskVM(String.valueOf(System.nanoTime()), boardId, title, "OPEN", null, null));
    }

    @Override public Result<TaskVM> updateTaskStatus(String token, String taskId, String newStatus) {
        return Result.ok(new TaskVM(taskId, "?", "Updated", newStatus, null, null));
    }
}