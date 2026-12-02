# Signature-only stubs for type-checking (sandbox use only)

Hand-written, signature-only stand-ins for the few Spring / Jakarta / project APIs used by the Mission Earth package so it can
be type-checked with plain `javac` when Maven Central is unreachable. This catches typos, wrong types and missing methods.
It does NOT run anything, does not check annotations' runtime behaviour, JPQL, Hibernate mapping or Spring wiring, and is
NOT a substitute for `mvn test`. Run: `bash scripts/typecheck-earth.sh`.
