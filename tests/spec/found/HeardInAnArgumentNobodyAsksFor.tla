---- MODULE HeardInAnArgumentNobodyAsksFor ----
\* Left never asks for its second argument, so that one never prints.
EXTENDS Integers, Sequences, FiniteSets, TLC
Left(a, b) == IF a > 0 /\ a < 9 THEN {i \in 1..9 : i # a} ELSE {b}
VARIABLES n, out
Init == n = 0 /\ out = <<>>
Next == /\ n < 5 /\ n' = n + 1
        /\ out' = <<Left(1, Print("never", 2)), Left(1, Print("never", 2)), Left(0, Print("once", 2)), Left(0, Print("once", 2))>>
====
