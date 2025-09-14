package ap.todo.server.view;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.function.Consumer;

/** Boards list with create & refresh. */
public class BoardsPanel extends JPanel {
    private final DefaultListModel<BoardVM> model = new DefaultListModel<>();
    private final JList<BoardVM> list = new JList<>(model);

    public BoardsPanel(Consumer<BoardVM> onOpenBoard, Runnable onCreateBoard, Runnable onRefresh) {
        setLayout(new BorderLayout(10,10));
        setBorder(BorderFactory.createEmptyBorder(10,10,10,10));

        var top = new JPanel(new BorderLayout());
        var title = new JLabel("Boards"); title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        var btns = new JPanel();
        var create = new JButton("New Board");
        var refresh= new JButton("Refresh");
        btns.add(create); btns.add(refresh);
        top.add(title, BorderLayout.WEST); top.add(btns, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new DefaultListCellRenderer(){
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                var c = super.getListCellRendererComponent(l, v, i, s, f);
                if (v instanceof BoardVM b) setText(b.name());
                return c;
            }
        });
        add(new JScrollPane(list), BorderLayout.CENTER);

        var open = new JButton("Open");
        add(Ui.rightAligned(open), BorderLayout.SOUTH);

        open.addActionListener(e -> {
            var b = list.getSelectedValue();
            if (b != null) onOpenBoard.accept(b);
        });
        create.addActionListener(e -> onCreateBoard.run());
        refresh.addActionListener(e -> onRefresh.run());
    }

    public void setBoards(BoardVM[] boards) {
        model.clear(); Arrays.stream(boards).forEach(model::addElement);
    }
}