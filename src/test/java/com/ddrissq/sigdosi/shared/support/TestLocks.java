package com.ddrissq.sigdosi.shared.support;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public record TestLocks(PlatformTransactionManager transactionManager, JdbcTemplate jdbc) {

    public static final String ADMINISTRATION_LOCK = "SELECT cast(pg_advisory_xact_lock(7411001) AS text)";

    /**
     * Holds a database lock, launches the requests in order so that each one queues behind it, and applies a change
     * that commits as the lock is released.
     */
    public <T> List<T> whileLocked(Runnable lock, Runnable change, List<Supplier<CompletableFuture<T>>> requests) {
        List<CompletableFuture<T>> responses = new ArrayList<>();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.setTimeout(60);
        try {
            transaction.executeWithoutResult(status -> {
                lock.run();
                requests.forEach(request -> {
                    responses.add(request.get());
                    awaitLockWaiters(responses.size());
                });
                change.run();
            });
            return responses.stream()
                    .map(response -> response.orTimeout(30, TimeUnit.SECONDS).join())
                    .toList();
        } finally {
            // Only has an effect when something failed; the lock is already released by then.
            responses.forEach(response -> response.cancel(true));
        }
    }

    private void awaitLockWaiters(int expected) {
        Instant limit = Instant.now().plus(Duration.ofSeconds(20));
        while (waiting() < expected) {
            if (Instant.now().isAfter(limit)) {
                throw new AssertionError("La petición nunca esperó el bloqueo");
            }
            try {
                Thread.sleep(25);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new AssertionError(ex);
            }
        }
    }

    private int waiting() {
        // A connection of its own, so that it does not join the transaction holding the lock.
        try (Connection connection = Objects.requireNonNull(jdbc.getDataSource()).getConnection();
             Statement statement = connection.createStatement()) {
            statement.setQueryTimeout(10);
            try (ResultSet result = statement.executeQuery("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname = current_database() AND wait_event_type = 'Lock'
                    """)) {
                result.next();
                return result.getInt(1);
            }
        } catch (SQLException ex) {
            throw new AssertionError(ex);
        }
    }

}
