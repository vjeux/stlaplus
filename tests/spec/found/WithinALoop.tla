---- MODULE WithinALoop ----
\* The loops in the instance read what stands in place of its constant.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
A == INSTANCE WithinALoopModule WITH K <- 2
B == INSTANCE WithinALoopModule WITH K <- 5
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<{<<A!D(j), B!D(j)>> : j \in 1..3, i \in 1..3}>>
====
