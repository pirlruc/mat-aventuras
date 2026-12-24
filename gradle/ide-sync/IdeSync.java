import java.io.File;
import java.util.Arrays;
import org.gradle.tooling.GradleConnector;
import org.gradle.tooling.ProjectConnection;
import org.gradle.tooling.model.GradleProject;

/**
 * Loads the build the way Android Studio does: through the Gradle Tooling API,
 * which reads gradle-wrapper.properties and never runs gradlew. Arguments are
 * the project directory and then the tasks to run after the model is loaded.
 */
public final class IdeSync {
    private IdeSync() {}

    public static void main(String[] args) {
        GradleConnector connector =
                GradleConnector.newConnector().forProjectDirectory(new File(args[0]));
        try (ProjectConnection connection = connector.connect()) {
            GradleProject root =
                    connection.model(GradleProject.class).setStandardError(System.err).get();
            root.getChildren().forEach(child -> System.out.println("synced " + child.getPath()));
            String[] tasks = Arrays.copyOfRange(args, 1, args.length);
            if (tasks.length > 0) {
                connection
                        .newBuild()
                        .forTasks(tasks)
                        .setStandardOutput(System.out)
                        .setStandardError(System.err)
                        .run();
            }
        } finally {
            connector.disconnect();
        }
    }
}
