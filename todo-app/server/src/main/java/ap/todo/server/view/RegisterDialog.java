package ap.todo.server.view;

import javax.swing.*;
import java.awt.*;

/** Simple register dialog. */
public class RegisterDialog extends JDialog {
    public RegisterDialog(JFrame owner, ViewClient client) {
        super(owner, "Register", true);
        setSize(360, 240);
        setLocationRelativeTo(owner);
        setLayout(new GridBagLayout());
        var c = new GridBagConstraints(); c.insets = new Insets(8,8,8,8);

        var user = new JTextField(16);
        var pass = new JPasswordField(16);
        var pass2= new JPasswordField(16);

        c.gridx=0; c.gridy=0; c.anchor=GridBagConstraints.EAST; add(new JLabel("Username:"), c);
        c.gridx=1; c.anchor=GridBagConstraints.WEST; add(user, c);
        c.gridx=0; c.gridy++; c.anchor=GridBagConstraints.EAST; add(new JLabel("Password:"), c);
        c.gridx=1; c.anchor=GridBagConstraints.WEST; add(pass, c);
        c.gridx=0; c.gridy++; c.anchor=GridBagConstraints.EAST; add(new JLabel("Confirm:"), c);
        c.gridx=1; c.anchor=GridBagConstraints.WEST; add(pass2, c);

        var ok = new JButton("Create"); var cancel = new JButton("Cancel");
        c.gridx=0; c.gridy++; c.gridwidth=2; c.anchor=GridBagConstraints.CENTER; var row = new JPanel(); row.add(ok); row.add(cancel); add(row, c);

        ok.addActionListener(e -> {
            var u = user.getText().trim();
            var p1 = new String(pass.getPassword());
            var p2 = new String(pass2.getPassword());
            if (u.isBlank() || p1.isBlank()) { Ui.error(this, "Fill all fields"); return; }
            if (!p1.equals(p2)) { Ui.error(this, "Passwords do not match"); return; }
            Ui.runWorker(this, () -> client.register(u, p1), res -> {
                if (res.ok) { Ui.info(this, "Account created. You can login now."); dispose(); }
                else Ui.error(this, res.error);
            });
        });
        cancel.addActionListener(e -> dispose());
    }
}