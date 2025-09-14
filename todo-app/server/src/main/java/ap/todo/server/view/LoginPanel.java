package ap.todo.server.view;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/** Login page with a link to Register. */
public class LoginPanel extends JPanel {
    public interface RegisterHandler { void openRegister(); }

    public LoginPanel(Consumer<String> onLoggedIn, RegisterHandler registerHandler) {
        setLayout(new GridBagLayout());
        var c = new GridBagConstraints();
        c.insets = new Insets(8,8,8,8);
        c.gridx = 0; c.gridy = 0; c.gridwidth = 2; c.anchor = GridBagConstraints.CENTER;

        var title = new JLabel("Todo List – Login"); title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));
        add(title, c);

        var user = new JTextField(18);
        var pass = new JPasswordField(18);
        c.gridy++; c.gridwidth = 1; c.anchor = GridBagConstraints.EAST; add(new JLabel("Username:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST; add(user, c);
        c.gridx = 0; c.gridy++; c.anchor = GridBagConstraints.EAST; add(new JLabel("Password:"), c);
        c.gridx = 1; c.anchor = GridBagConstraints.WEST; add(pass, c);

        var loginBtn = new JButton("Login");
        var regBtn   = new JButton("Register…");
        c.gridx = 0; c.gridy++; c.gridwidth = 2; c.anchor = GridBagConstraints.CENTER;
        var btns = new JPanel(); btns.add(loginBtn); btns.add(regBtn); add(btns, c);

        loginBtn.addActionListener(e -> {
            var u = user.getText().trim();
            var p = new String(pass.getPassword());
            if (u.isBlank() || p.isBlank()) { Ui.error(this, "Please enter username and password"); return; }
            Ui.runWorker(this, () -> Ui.client(this).login(u, p), res -> {
                if (res.ok) onLoggedIn.accept(res.data); else Ui.error(this, res.error);
            });
        });
        regBtn.addActionListener(e -> registerHandler.openRegister());
    }
}