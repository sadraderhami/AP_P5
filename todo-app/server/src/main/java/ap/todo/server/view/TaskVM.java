package ap.todo.server.view;

import java.time.LocalDate;

/** View model for a task. */
public record TaskVM(String id, String boardId, String title, String status, String assignee, LocalDate due) { }