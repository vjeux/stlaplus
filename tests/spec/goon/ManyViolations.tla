---- MODULE ManyViolations ----
\* 8,000 states violate the invariant, and there is no error at all: with `-continue` each of them is printed, and the exit code is 0. Several workers come to something that is violated at the same time, again and again. What they write down for that is shared by all of them.
\* workers: 4 8
EXTENDS Integers, FiniteSets
VARIABLES x, y
Init == x \in 1..1000 /\ y = 0
Next == y = 0 /\ y' \in 1..8 /\ x' = x
Inv == y = 0 \/ Cardinality({z \in SUBSET (1..6) : x % 7 \in z}) < 0
====
