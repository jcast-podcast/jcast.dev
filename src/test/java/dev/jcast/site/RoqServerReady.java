package dev.jcast.site;

import io.quarkus.test.junit.callback.QuarkusTestBeforeTestExecutionCallback;
import io.quarkus.test.junit.callback.QuarkusTestMethodContext;

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.time.Instant;

/**
 * Waits, before each test, until the static server of {@code @RoqAndRoll} answers.
 * <p>
 * quarkus-roq-testing 2.2.1 starts that server when the test instance is made and closes it after the class, both
 * without waiting. The first requests of a class could then be refused, and with one shared port a class could start
 * while the previous one was still closing it. So every test class has its own port ({@code @RoqAndRoll(port = ...)}),
 * and this callback waits for it. Registered in META-INF/services.
 */
public class RoqServerReady implements QuarkusTestBeforeTestExecutionCallback {

    private static final Duration PATIENCE = Duration.ofSeconds(15);

    @Override
    public void beforeTestExecution(QuarkusTestMethodContext context) {
        Integer port = roqPort(context.getTestInstance().getClass());
        if (port == null) {
            return;
        }
        Instant deadline = Instant.now().plus(PATIENCE);
        while (Instant.now().isBefore(deadline)) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress("localhost", port), 200);
                return;
            } catch (IOException notYet) {
                pause();
            }
        }
        throw new IllegalStateException("the Roq test server on port " + port + " did not start within " + PATIENCE);
    }

    /** The port of the class's @RoqAndRoll, read by name: the test runs in Quarkus's own class loader. */
    private static Integer roqPort(Class<?> testClass) {
        for (Annotation annotation : testClass.getAnnotations()) {
            if (annotation.annotationType().getName().equals("io.quarkiverse.roq.testing.RoqAndRoll")) {
                try {
                    return (Integer) annotation.annotationType().getMethod("port").invoke(annotation);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException("cannot read the port of @RoqAndRoll", e);
                }
            }
        }
        return null;
    }

    private static void pause() {
        try {
            Thread.sleep(50);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for the Roq test server", e);
        }
    }
}
