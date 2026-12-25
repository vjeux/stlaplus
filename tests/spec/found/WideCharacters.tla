---- MODULE WideCharacters ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = "a"
Next == n < 10 /\ n' = n + 1 /\ x' \in {"a", "š", "b"}
====
