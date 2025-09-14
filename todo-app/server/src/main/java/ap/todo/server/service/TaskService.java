// server/src/main/java/ap/todo/server/service/TaskService.java
package ap.todo.server.service;

import ap.todo.server.model.Task;
import ap.todo.server.repo.TaskFileRepo;

import java.util.List;
import java.util.Objects;

public final class TaskService {
    private final TaskFileRepo repo;

    public TaskService(TaskFileRepo repo) { this.repo = Objects.requireNonNull(repo); }

    public Task add(String boardId, String title, String desc, String priority) {
        if (boardId == null || boardId.isBlank()) throw new IllegalArgumentException("board_id_required");
        if (title == null || title.isBlank())     throw new IllegalArgumentException("title_required");
        Task t = Task.of(boardId, title.trim(), desc, priority);
        return repo.add(t);
    }

    public List<Task> list(String boardId) {
        if (boardId == null || boardId.isBlank()) throw new IllegalArgumentException("board_id_required");
        return repo.listByBoard(boardId);
    }

    public void updateStatus(String taskId, String newStatus) {
        if (taskId == null || taskId.isBlank())     throw new IllegalArgumentException("task_id_required");
        if (newStatus == null || newStatus.isBlank()) throw new IllegalArgumentException("status_required");
        if (!isValidStatus(newStatus)) throw new IllegalArgumentException("invalid_status");
        boolean ok = repo.updateStatus(taskId, newStatus);
        if (!ok) throw new java.util.NoSuchElementException("task_not_found");
    }

    public void delete(String taskId) {
        if (taskId == null || taskId.isBlank()) throw new IllegalArgumentException("task_id_required");
        boolean ok = repo.delete(taskId);
        if (!ok) throw new java.util.NoSuchElementException("task_not_found");
    }

    public String boardOf(String taskId) { return repo.boardOf(taskId); }

    private static boolean isValidStatus(String s) {
        return "todo".equalsIgnoreCase(s) || "inProgress".equalsIgnoreCase(s) || "done".equalsIgnoreCase(s);
    }
}
