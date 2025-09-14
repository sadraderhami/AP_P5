package ap.todo.server.view;

import javax.swing.*;
import java.awt.*;

/** Main window hosting pages via CardLayout. */
public class AppFrame extends JFrame {
    private final ViewClient client;
    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);

    private String token;       // set on login
    private BoardVM currentBoard;

    public AppFrame(ViewClient client) {
        super("Todo List");
        this.client = client;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(960, 640);
        setLocationRelativeTo(null);

        var login = new LoginPanel(this::onLogin, this::onOpenRegister);
        var boards = new BoardsPanel(this::onBoardSelected, this::onCreateBoard, this::refreshBoards);
        var tasks  = new TasksPanel(this::onAddTask, this::onChangeTaskStatus, this::onBackToBoards);

        root.add(login,  "login");
        root.add(boards, "boards");
        root.add(tasks,  "tasks");
        setContentPane(root);
        cards.show(root, "login");
    }

    /* ------------------ Navigation callbacks ------------------ */
    private void onLogin(String token) {
        this.token = token;
        refreshBoards();
        cards.show(root, "boards");
    }

    private void onOpenRegister() { new RegisterDialog(this, client).setVisible(true); }

    private void onBoardSelected(BoardVM b) {
        this.currentBoard = b;
        refreshTasks();
        cards.show(root, "tasks");
    }

    private void onBackToBoards() { cards.show(root, "boards"); }

    /* ------------------ Data refresh ------------------ */
    void refreshBoards() {
        var panel = Ui.findChild(root, BoardsPanel.class);
        if (panel == null) return;
        Ui.runWorker(this, () -> client.listBoards(token), res -> {
            if (res.ok) panel.setBoards(res.data);
            else Ui.error(this, res.error);
        });
    }

    void refreshTasks() {
        var panel = Ui.findChild(root, TasksPanel.class);
        if (panel == null || currentBoard == null) return;
        Ui.runWorker(this, () -> client.listTasks(token, currentBoard.id()), res -> {
            if (res.ok) panel.setTasks(currentBoard, res.data);
            else Ui.error(this, res.error);
        });
    }

    /* ------------------ Actions ------------------ */
    private void onCreateBoard() {
        String name = JOptionPane.showInputDialog(this, "Board name:", "New Board", JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) return;
        Ui.runWorker(this, () -> client.createBoard(token, name.trim()), res -> {
            if (!res.ok) Ui.error(this, res.error); else refreshBoards();
        });
    }

    private void onAddTask(String title) {
        if (currentBoard == null) return;
        Ui.runWorker(this, () -> client.addTask(token, currentBoard.id(), title), res -> {
            if (!res.ok) Ui.error(this, res.error); else refreshTasks();
        });
    }

    private void onChangeTaskStatus(String taskId, String newStatus) {
        Ui.runWorker(this, () -> client.updateTaskStatus(token, taskId, newStatus), res -> {
            if (!res.ok) Ui.error(this, res.error); else refreshTasks();
        });
    }
}