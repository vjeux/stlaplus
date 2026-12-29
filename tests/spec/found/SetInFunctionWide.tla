---- MODULE SetInFunctionWide ----
\* many states
\* A function with sets: what a step puts into one of them has bits for 128 numbers, and the row has some of these. A set of several words has to get the list of the row, or all of these steps are left to TLC.
EXTENDS Integers, FiniteSets
VARIABLES n, s
Init == n = 0 /\ s = [i \in 1..3 |-> {}]
Next == /\ n < 60 /\ n' = n + 1
        /\ \E i \in 1..3 : LET x == ((n * 37) % 100) - 1 IN x \notin s[i] /\ s' = [s EXCEPT ![i] = @ \cup {x}] /\ (i = 1 \/ n % 9 = i)
Inv == \A i \in 1..3 : s[i] \subseteq -1..98 /\ Cardinality(s[i]) <= n
====
