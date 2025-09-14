package ap.todo.server.view;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Small Swing helpers to keep UI code tidy. */
public final class Ui {
    private Ui() {}

    public static void initLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
    }

    /** Run a background job and deliver result on EDT. */
    public static <T> void runWorker(Component parent, Callable<T> job, Consumer<T> onDone) {
        new SwingWorker<T,Void>() {
            @Override protected T doInBackground() throws Exception { return job.call(); }
            @Override protected void done() {
                try { onDone.accept(get()); }
                catch (Exception e) { error(parent, e.getMessage() == null ? e.toString() : e.getMessage()); }
            }
        }.execute();
    }

    /** Walk the component tree to find a child of type K. */
    @SuppressWarnings("unchecked")
    public static <K> K findChild(Container root, Class<K> type) {
        for (Component c : root.getComponents()) {
            if (type.isInstance(c)) return (K) c;
            if (c instanceof Container cc) {
                var r = findChild(cc, type);
                if (r != null) return r;
            }
        }
        return null;
    }

    /** Wrap a component right-aligned. */
    public static JPanel rightAligned(JComponent inner) {
        var p = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        p.add(inner);
        return p;
    }

    public static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(parent), msg, "Error", JOptionPane.ERROR_MESSAGE);
    }
    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(SwingUtilities.getWindowAncestor(parent), msg, "Info", JOptionPane.INFORMATION_MESSAGE);
    }

    /** Access the ViewClient associated with any component via top-level frame. */
    public static ViewClient client(Component any) {
        var w = SwingUtilities.getWindowAncestor(any);
        if (w instanceof AppFrame f) {
            try {
                var fld = AppFrame.class.getDeclaredField("client");
                fld.setAccessible(true);
                return (ViewClient) fld.get(f);
            } catch (Exception e) {
                throw new IllegalStateException("Cannot access client from AppFrame", e);
            }
        }
        throw new IllegalStateException("Client not found");
    }
}