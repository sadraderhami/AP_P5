// server/src/main/java/ap/todo/server/service/TaskService.java
package ap.todo.server.service;

import ap.todo.server.model.Task;
import ap.todo.server.repo.TaskFileRepo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class TaskService {
    private final TaskFileRepo repo;

    public TaskService(TaskFileRepo repo) {
        this.repo = Objects.requireNonNull(repo);
    }

    public Task add(String boardId, String title, String desc, String priority) {
        if (boardId == null || boardId.isBlank()) throw new IllegalArgumentException("board_id_required");
        if (title == null || title.isBlank()) throw new IllegalArgumentException("title_required");
        Task t = Task.of(boardId, title.trim(), desc, priority);
        return repo.add(t);
    }

    public List<Task> list(String boardId) {
        if (boardId == null || boardId.isBlank()) throw new IllegalArgumentException("board_id_required");
        return repo.listByBoard(boardId);
    }

    public void updateStatus(String taskId, String newStatus) {
        if (taskId == null || taskId.isBlank()) throw new IllegalArgumentException("task_id_required");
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

    public String boardOf(String taskId) {
        return repo.boardOf(taskId);
    }

    private static boolean isValidStatus(String s) {
        return "todo".equalsIgnoreCase(s) || "inProgress".equalsIgnoreCase(s) || "done".equalsIgnoreCase(s);
    }

    public List<Task> listSorted(String boardId, String sort, String order) {
        List<Task> out = new ArrayList<>(repo.listByBoard(boardId)); // repo already filters by board
        Comparator<Task> cmp = buildComparator(sort);
        if ("desc".equalsIgnoreCase(order)) cmp = cmp.reversed();
        cmp = cmp.thenComparing(t -> t.createdAt, Comparator.nullsLast(Comparator.naturalOrder()));
        out.sort(cmp);
        return out;
    }

    private Comparator<Task> buildComparator(String sort) {
        String s = (sort == null ? "createdAt" : sort.trim().toLowerCase());
        return switch (s) {
            case "title" -> Comparator.comparing(t -> safeLower(t.title), Comparator.naturalOrder());
            case "priority" -> Comparator.comparing(this::priorityRank, Comparator.naturalOrder());
            // default -> createdAt
            default -> Comparator.comparing(t -> t.createdAt, Comparator.nullsLast(Comparator.naturalOrder()));
        };
    }

    private static String safeLower(String s) {
        return (s == null ? "" : s.toLowerCase());
    }

    private int priorityRank(Task t) {
        String p = (t == null ? null : t.priority);
        if (p == null) return Integer.MAX_VALUE; // nulls last
        return switch (p.toUpperCase()) {
            case "LOW" -> 0;
            case "MEDIUM" -> 1;
            case "HIGH" -> 2;
            default -> Integer.MAX_VALUE; // ناشناخته‌ها آخر
        };
    }
}
