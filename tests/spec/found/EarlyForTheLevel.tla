---- MODULE EarlyForTheLevel ----
\* D asks for the level, and while the constants get their values there is none: then TLCGet fails, and A has no value.
EXTENDS Integers, Sequences, FiniteSets, TLC
D(k) == IF k > 5 THEN TLCGet("level") ELSE Cardinality({i \in 1..5 : i # k})
A == <<{D(j) : i \in 1..900, j \in 1..2}, D(1), D(1), D(2)>>
B == <<{D(j) : i \in 1..900, j \in 1..2}, D(6)>>
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 3 /\ n' = n + 1
        /\ out' = <<A, D(1), D(6)>>
        /\ PrintT(out')
====
