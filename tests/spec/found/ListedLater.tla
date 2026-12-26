---- MODULE ListedLater ----
(* The same with a filter that depends on the state: Cardinality lists it, and then TLC compares x with its members. In `First` it is the other way round, and nothing fails. *)
EXTENDS Integers, FiniteSets
CONSTANTS m1, m2, m3
VARIABLES n, x, y
Some == {q \in [{m1, m2, m3} -> {1, 2}] : q[m1] = 1 + n - n}
First(s) == x \in s \/ Cardinality(s) = 4
Then(s) == Cardinality(s) = 4 /\ x \in s
Init == n = 0 /\ x \in [0..2 -> {1, 2}] /\ y = 0
Next == n < 40 /\ n' = n + 1 /\ x' = x /\ y' = (IF n > 5 /\ First(Some) THEN n % 2 ELSE IF n = 35 /\ Then(Some) THEN 1 ELSE y)
Inv == n < 38 \/ Then(Some)
====
