# Minimal JUnit shim (sandbox use only)

Lets the real JUnit 5 test sources for **pure-Java** classes (no Spring/JPA) run with plain `javac` when Maven Central is
unreachable. It supports only `@Test`, `assertTrue/False/Equals/Null`. It is NOT Surefire and does not replace `mvn test`;
results from it are reported as "executed under shim", never as Maven passes.

    javac -d /tmp/out tools/junit-shim/org/junit/jupiter/api/*.java tools/junit-shim/Run.java <main files> <test files>
    java -cp /tmp/out Run <fully.qualified.TestClass> ...
