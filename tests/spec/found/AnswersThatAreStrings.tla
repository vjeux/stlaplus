---- MODULE AnswersThatAreStrings ----
\* Definitions that make strings: TLC orders strings by when they were made.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
Loop(n) == \A i \in 0..n : \E j \in 0..3 : j >= 0
F(s) == s \o ToString(\A i \in 0..1 : \E j \in 0..1 : j >= i)
T(n) == {F("b"), F("a"), F("b"), "c", F("0")}
Asked(z) == IF z > 90 THEN <<>> ELSE <<T(1), T(2), F("b") = "bTRUE", {"zz", F("zz"), "a"}>>
Init == x = 0 /\ y = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ y' = 1 - y /\ out' = Asked(x)
====
