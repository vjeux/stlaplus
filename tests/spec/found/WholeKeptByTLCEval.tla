---- MODULE WholeKeptByTLCEval ----
\* Constants and assumptions with TLCEval in a loop: there is no name around them for TLC, so TLCEval keeps what it has worked out, and prints once.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
A == \A i \in 1..3 : TLCEval(Print("kept", 1)) = 1
B == {i + TLCEval(Print("kept2", 2)) : i \in 1..3}
C == [i \in 1..3 |-> TLCEval(RandomElement(1..1000))]
D == C[1] = C[2] /\ C[2] = C[3]
E == LET t == TLCEval(Print("kept3", 3)) IN \A i \in 1..2 : t + TLCEval(Print("kept4", 3)) > i
ASSUME \A i \in 1..3 : TLCEval(Print("kept5", i > 0))
ASSUME \A i \in 1..3 : TLCEval(PrintT("kept6"))
ASSUME \E i \in 1..3 : i + TLCEval(Print("kept7", 0)) = 3
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<A, B, D, E>>
====
