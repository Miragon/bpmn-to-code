package io.miragon.bpmn.adapter;

import java.util.List;
import java.util.stream.Stream;
import org.apache.maven.model.Build;
import org.apache.maven.project.MavenProject;

/**
 * Tells which modules of a build declare this plugin on their own account, seen from the module the goal runs in.
 * A module that only inherits the declaration of the running module does not count: the run may be meant for both.
 */
final class PluginDeclarations {

	private static final String PLUGIN_KEY = "io.miragon:bpmn-to-code-maven";

	private final MavenProject runningModule;

	PluginDeclarations(MavenProject runningModule) {
		this.runningModule = runningModule;
	}

	List<String> declaredOutside(List<MavenProject> modules) {
		return modules.stream()
				.filter(module -> !module.equals(runningModule))
				.filter(module -> hasPlugin(module) && !inheritsFromRunningModule(module))
				.map(MavenProject::getArtifactId)
				.toList();
	}

	private boolean inheritsFromRunningModule(MavenProject module) {
		List<MavenProject> lineage = Stream.iterate(module, ancestor -> ancestor != null, MavenProject::getParent).toList();
		return hasPlugin(runningModule)
				&& lineage.contains(runningModule)
				&& lineage.subList(0, lineage.indexOf(runningModule)).stream().noneMatch(PluginDeclarations::declaresInOwnPom);
	}

	private static boolean hasPlugin(MavenProject module) {
		return module.getPlugin(PLUGIN_KEY) != null;
	}

	private static boolean declaresInOwnPom(MavenProject module) {
		Build build = module.getOriginalModel().getBuild();
		return build != null && build.getPluginsAsMap().containsKey(PLUGIN_KEY);
	}
}
