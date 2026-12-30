package io.miragon.bpmn.adapter;

import io.miragon.bpmn.domain.RejectedModelException;
import io.miragon.bpmn.domain.shared.ProcessEngine;
import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/**
 * The parameters every BPMN goal needs: where the models are and which engine they target.
 * Every parameter is required, as in Gradle; relative paths resolve against the project directory.
 */
public abstract class AbstractBpmnMojo extends AbstractMojo {

	private static final String PLUGIN_KEY = "io.miragon:bpmn-to-code-maven";

	@Parameter(defaultValue = "${project}", readonly = true)
	private MavenProject project;

	@Parameter(defaultValue = "${reactorProjects}", readonly = true)
	private List<MavenProject> selectedModules = List.of();

	@Parameter(defaultValue = "${mojoExecution}", readonly = true)
	private MojoExecution execution;

	@Parameter(defaultValue = "${project.basedir}", readonly = true)
	private File projectDirectory;

	/**
	 * The directory filePattern is resolved against.
	 */
	@Parameter(property = "baseDir")
	private String baseDir;

	/**
	 * Pattern for locating the BPMN files, relative to baseDir.
	 */
	@Parameter(property = "filePattern")
	private String filePattern;

	/**
	 * Target process-engine of the BPMN files.
	 * Valid values: ZEEBE, CAMUNDA_7, OPERATON.
	 */
	@Parameter(property = "processEngine")
	private String processEngine;

	@Override
	public final void execute() throws MojoFailureException {
		if (isDirectCall()) {
			warnAboutSkippedModules();
			run();
		} else {
			run();
		}
	}

	protected abstract void run() throws MojoFailureException;

	private boolean isDirectCall() {
		return execution != null && execution.getSource() == MojoExecution.Source.CLI;
	}

	/**
	 * Maven runs a goal that works without a POM once per direct call, in the first module, and skips the others.
	 */
	private void warnAboutSkippedModules() {
		List<String> skippedModules = namesOfSkippedModules();
		if (!skippedModules.isEmpty()) {
			getLog().warn("This direct call runs only in '" + project.getArtifactId() + "'. Not processed: "
					+ String.join(", ", skippedModules)
					+ ". Call the goal once per module with -pl <module>, or bind it to the generate-sources phase.");
		}
	}

	private List<String> namesOfSkippedModules() {
		return selectedModules.stream()
				.filter(module -> !module.equals(project) && module.getPlugin(PLUGIN_KEY) != null)
				.map(MavenProject::getArtifactId)
				.toList();
	}

	protected String baseDir() throws MojoFailureException {
		return projectPath("baseDir", baseDir);
	}

	protected String filePattern() throws MojoFailureException {
		return required("filePattern", filePattern);
	}

	protected ProcessEngine processEngine() throws MojoFailureException {
		return EnumParameter.parse("processEngine", processEngine, ProcessEngine.class);
	}

	protected String projectPath(String name, String value) throws MojoFailureException {
		Path path = Path.of(required(name, value));
		Path projectRoot = projectDirectory == null ? Path.of("").toAbsolutePath() : projectDirectory.toPath();
		return projectRoot.resolve(path).normalize().toString();
	}

	/**
	 * Runs {@code run}, failing the build with the message of a model the generator rejects, which the user has to fix,
	 * rather than with an error of the plugin.
	 */
	protected static <T> T failingOnRejectedModels(Supplier<T> run) throws MojoFailureException {
		try {
			return run.get();
		} catch (RejectedModelException rejection) {
			throw new MojoFailureException(rejection.getMessage(), rejection);
		}
	}

	protected static void failingOnRejectedModels(Runnable run) throws MojoFailureException {
		failingOnRejectedModels(() -> {
			run.run();
			return null;
		});
	}

	protected static String required(String name, String value) throws MojoFailureException {
		if (value == null || value.isBlank()) {
			throw new MojoFailureException(name + " is required");
		}
		return value;
	}
}
