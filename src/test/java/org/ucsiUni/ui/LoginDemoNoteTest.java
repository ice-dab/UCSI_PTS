package org.ucsiUni.ui;

import org.junit.jupiter.api.Test;
import org.ucsiUni.core.service.DemoData;
import org.ucsiUni.ui.screen.Screens;
import org.ucsiUni.ui.theme.Theme;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginDemoNoteTest {

    private static void walk(Component c, List<String> labels, List<String> buttons) {
        if (c instanceof JLabel l && l.getText() != null) {
            labels.add(l.getText());
        }
        if (c instanceof AbstractButton b && b.getText() != null) {
            buttons.add(b.getText());
        }
        if (c instanceof Container k) {
            for (Component child : k.getComponents()) {
                walk(child, labels, buttons);
            }
        }
    }

    @Test
    void loginShowsOnlyAdminCredentialsAndKeepsSignIn() {
        Theme.apply(Theme.Mode.LIGHT);
        List<String> labels = new ArrayList<>();
        List<String> buttons = new ArrayList<>();
        walk(Screens.loginScreen(new Screens.Ctx(null, null, null, null, null)), labels, buttons);
        for (String s : new String[] {DemoData.ADMIN_EMAIL, DemoData.ADMIN_PASSWORD}) {
            assertTrue(labels.stream().anyMatch(t -> t.contains(s)), "missing label: " + s);
        }
        assertTrue(labels.stream().noneMatch(t -> t.contains("passenger1@") || t.contains("student1@")),
                "sample passenger accounts must not be listed");
        assertTrue(buttons.contains("Sign in"), "Sign in button missing");
    }
}
