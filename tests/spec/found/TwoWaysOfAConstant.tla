---- MODULE TwoWaysOfAConstant ----
\* Without a constraint nobody looks at a next state before its fingerprint. So the code sorts such a set itself, and TLC does not work it out once more, which can take long.
\* count: total: 3 by code, 0 with TLC, entered 1 times, 0 initial states by code
EXTENDS Integers
VARIABLES n, v
Init == n = 0 /\ v = {}
Next == n < 7 /\ n' = n + 1 /\ v' = {[z \in {1, 2} |-> 1], <<1, 1>>}
====
