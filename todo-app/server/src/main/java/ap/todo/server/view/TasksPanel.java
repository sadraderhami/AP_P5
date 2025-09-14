package ap.todo.server.view;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Tasks view for a selected board. */
public class TasksPanel extends JPanel {
    private final TaskTableModel model = new TaskTableModel();
    private final JTable table = new JTable(model);
    private final JTextField addField = new JTextField(28);

    private BoardVM board;

    public TasksPanel(Consumer<String> onAddTask, BiConsumer<String,String> onChangeStatus, Runnable onBack) {
        setLayout(new BorderLayout(10,10));
        setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        // Top bar
        var top = new JPanel(new BorderLayout());
        var title = new JLabel("Tasks");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        top.add(title, BorderLayout.WEST);

        var back = new JButton("← Boards");
        back.addActionListener(e -> onBack.run());
        top.add(back, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        // Center table
        table.setFillsViewportHeight(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

        // Bottom add row
        var bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        var addBtn = new JButton("Add Task");
        bottom.add(new JLabel("Title:")); bottom.add(addField); bottom.add(addBtn);
        add(bottom, BorderLayout.SOUTH);

        addBtn.addActionListener(e -> {
            var titleTxt = addField.getText().trim();
            if (titleTxt.isBlank()) return;
            onAddTask.accept(titleTxt);
            addField.setText("");
        });

        // Popup to change status
        var popup = new JPopupMenu();
        for (var s : new String[]{"OPEN","IN_PROGRESS","DONE"}) {
            var item = new JMenuItem("Set " + s);
            item.addActionListener(e -> {
                int row = table.getSelectedRow();
                if (row >= 0) {
                    var t = model.tasks.get(row);
                    onChangeStatus.accept(t.id(), s);
                }
            });
            popup.add(item);
        }
        table.setComponentPopupMenu(popup);
    }

    public void setTasks(BoardVM board, TaskVM[] tasks) {
        this.board = board;
        model.setTasks(tasks);
    }

    /* ----------------- Table model ----------------- */
    static final class TaskTableModel extends AbstractTableModel {
        private final String[] cols = {"Title", "Status", "Assignee", "Due"};
        private final Class<?>[] types = {String.class, String.class, String.class, String.class};
        private final List<TaskVM> tasks = new ArrayList<>();

        public void setTasks(TaskVM[] ts) {
            tasks.clear();
            if (ts != null) for (var t : ts) tasks.add(t);
            fireTableDataChanged();
        }

        @Override public int getRowCount() { return tasks.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int col) { return cols[col]; }
        @Override public Class<?> getColumnClass(int col) { return types[col]; }

        @Override public Object getValueAt(int row, int col) {
            var t = tasks.get(row);
            return switch (col) {
                case 0 -> t.title();
                case 1 -> t.status();
                case 2 -> t.assignee();
                case 3 -> t.due() == null ? "" : t.due().toString();
                default -> "";
            };
        }
    }
}