package feastcraft.worldgenprofile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Runs async-profiler against this process, writing one collapsed-stacks file per region. */
record Sampler(String asprof, Path directory) {
    void start() {
        run("start", "-e", "cpu", "-i", "1ms", "-t", "-j", "512");
    }

    void stop(String region) {
        run("stop", "-t", "-o", "collapsed", "-f", directory.resolve(region + ".collapsed").toString());
    }

    private void run(String... arguments) {
        List<String> command = new ArrayList<>(List.of(asprof));
        command.addAll(List.of(arguments));
        command.add(Long.toString(ProcessHandle.current().pid()));
        try {
            int status = new ProcessBuilder(command).inheritIO().start().waitFor();
            if (status != 0) {
                throw new IllegalStateException(command + " exited with " + status);
            }
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("could not run " + command, e);
        }
    }
}
