package ap.todo.server.view;

/** Minimal client API the view depends on. Implement this using your networking layer. */
public interface ViewClient {
    Result<String>   login(String username, String password);
    Result<String>   register(String username, String password);
    Result<BoardVM[]> listBoards(String token);
    Result<BoardVM>    createBoard(String token, String name);
    Result<TaskVM[]>   listTasks(String token, String boardId);
    Result<TaskVM>     addTask(String token, String boardId, String title);
    Result<TaskVM>     updateTaskStatus(String token, String taskId, String newStatus);
}