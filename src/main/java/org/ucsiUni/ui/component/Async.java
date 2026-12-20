package org.ucsiUni.ui.component;

import org.ucsiUni.shared.AppException;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The ONLY bridge between screens and services. Every service call runs off
 * the EDT; controls can be disabled while work runs; results land on EDT.
 * Note: one shared daemon thread pool; add per-task timeouts when a slow
 * query ever needs cancelling from the UI.
 */
public final class Async {

    private static final Logger LOG = Logger.getLogger(Async.class.getName());
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4, runnable -> {
        Thread thread = new Thread(runnable, "pts-async");
        thread.setDaemon(true);
        return thread;
    });

    private Async() {
    }

    public interface Handler<T> {
        void onSuccess(T value);

        default void onError(AppException error) {
            Toast.showError(null, error.getMessage());
        }

        default void onDone() {
        }
    }

    public static <T> void run(Callable<T> task, List<? extends Component> disableWhileRunning,
                               Handler<? super T> handler) {
        run(task, disableWhileRunning, handler, true);
    }

    public static <T> void run(Callable<T> task, List<? extends Component> disableWhileRunning,
                               Handler<? super T> handler, boolean showErrors) {
        List<Component> disabled = disableControls(disableWhileRunning);
        SwingWorker<T, Void> worker = new SwingWorker<>() {
            @Override
            protected T doInBackground() throws Exception {
                return task.call();
            }

            @Override
            protected void done() {
                try {
                    T value = get();
                    handler.onSuccess(value);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    AppException appError = toAppException(cause);
                    LOG.log(Level.WARNING, "Async task failed: {0}", appError.getMessage());
                    if (showErrors) {
                        handler.onError(appError);
                    }
                } finally {
                    enableControls(disabled);
                    handler.onDone();
                }
            }
        };
        EXECUTOR.execute(worker::execute);
    }

    public static <T> void run(Callable<T> task, Handler<? super T> handler) {
        run(task, List.of(), handler);
    }

    /** Sync path for smoke/screenshot runs only; callers must not be on the EDT. */
    public static <T> T callSync(Callable<T> task) {
        try {
            return task.call();
        } catch (AppException e) {
            throw e;
        } catch (Exception e) {
            throw toAppException(e);
        }
    }

    private static final String GENERIC_MESSAGE = "Something went wrong. Please try again.";

    public static AppException toAppException(Throwable throwable) {
        if (throwable instanceof AppException app) {
            return app;
        }
        if (throwable != null) {
            LOG.log(Level.WARNING, "Unexpected failure ({0}): {1}",
                    new Object[]{throwable.getClass().getName(), throwable.getMessage()});
        }
        return new AppException(GENERIC_MESSAGE, throwable);
    }

    public static String humanMessage(Throwable throwable) {
        return toAppException(throwable).getMessage();
    }

    private static List<Component> disableControls(List<? extends Component> components) {
        if (components == null || components.isEmpty()) {
            return List.of();
        }
        List<Component> disabled = new ArrayList<>();
        Runnable disable = () -> {
            for (Component component : components) {
                if (component != null && component.isEnabled()) {
                    disabled.add(component);
                    component.setEnabled(false);
                }
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            disable.run();
        } else {
            SwingUtilities.invokeLater(disable);
        }
        return disabled;
    }

    private static void enableControls(List<Component> disabled) {
        for (Component component : disabled) {
            component.setEnabled(true);
        }
    }

    /** Small helper so screens stay one-liners for common actions. */
    public static Action action(String label, Runnable runnable) {
        return new AbstractAction(label) {
            @Override
            public void actionPerformed(ActionEvent event) {
                runnable.run();
            }
        };
    }

    /** Wires Enter to a primary action and Esc to a cancel/close action on a root pane. */
    public static void keyboard(JComponent root, Runnable primary, Runnable cancel) {
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0), "pts-enter");
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "pts-esc");
        root.getActionMap().put("pts-enter", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (primary != null) {
                    primary.run();
                }
            }
        });
        root.getActionMap().put("pts-esc", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) {
                if (cancel != null) {
                    cancel.run();
                }
            }
        });
    }
}
