# Photo Lab: student skeleton

Package `org.threads.photolab`, JDK 17 or later.

    javac -d out $(find src -name '*.java')
    java -Xmx2g -cp out org.threads.photolab.PhotoLab                  # parts 1 and 2
    java -Xmx2g -cp out org.threads.photolab.PhotoLab part3            # extension
    java -cp out org.threads.photolab.PhotoLab size=600 repeats=2      # quick test with smaller images

The project compiles and runs as it is: the placeholders filter in a single thread and report every
image as failed, and the driver prints MISMATCH lines until you implement the TODOs.

Implement the places marked `TODO (student)` in: `NamedThreadFactory`, `Pools.close`, `ParallelFilter`,
`Pipeline.process`, `BatchRunner`, `SequentialRunner.processOne`, and (extension) `StarvationDemo`.
All other files are given: do not change them.

### References
See also: [Photo Lab - Methodical instructions.md](Photo%20Lab%20-%20Methodical%20instructions.md)