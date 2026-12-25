---- MODULE StringOrder ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, x
Init == n = 0 /\ x = {}
Next == n' = n + 1 /\ x' = IF n < 10 THEN {"k" \o ToString(n)} ELSE {"z" \o "1", "k" \o ToString(5)}
Inv == n < 12
====
