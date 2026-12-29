package com.isp.ui.components;

import com.isp.db.DataAccessException;
import com.isp.security.AccessDeniedException;
import com.isp.service.ValidationException;
import javafx.application.Platform;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Exécute les accès base de données hors du thread JavaFX, puis revient
 * sur le thread de l'interface pour afficher le résultat ou l'erreur.
 */
public final class Async {

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "isp-db-worker");
        t.setDaemon(true);
        return t;
    });

    @FunctionalInterface
    public interface Work {
        void run() throws Exception;
    }

    private Async() {
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess) {
        run(work, onSuccess, Async::showError);
    }

    public static <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<Throwable> onError) {
        EXEC.submit(() -> {
            try {
                T result = work.call();
                Platform.runLater(() -> onSuccess.accept(result));
            } catch (Throwable t) {
                if (isUnexpected(t)) {
                    t.printStackTrace();
                }
                Platform.runLater(() -> onError.accept(t));
            }
        });
    }

    /** Variante sans valeur de retour. */
    public static void exec(Work work, Runnable onSuccess) {
        run(() -> {
            work.run();
            return Boolean.TRUE;
        }, ok -> onSuccess.run());
    }

    public static void exec(Work work, Runnable onSuccess, Consumer<Throwable> onError) {
        run(() -> {
            work.run();
            return Boolean.TRUE;
        }, ok -> onSuccess.run(), onError);
    }

    public static void showError(Throwable t) {
        Toast.error(message(t));
    }

    /** Message lisible pour l'utilisateur. */
    public static String message(Throwable t) {
        if (t instanceof ValidationException || t instanceof AccessDeniedException || t instanceof DataAccessException
                || t instanceof IllegalArgumentException || t instanceof IllegalStateException) {
            return t.getMessage();
        }
        return "Erreur inattendue : " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
    }

    private static boolean isUnexpected(Throwable t) {
        return !(t instanceof ValidationException || t instanceof AccessDeniedException
                || t instanceof com.isp.db.DatabaseStartupException);
    }

    public static void shutdown() {
        EXEC.shutdownNow();
    }
}
