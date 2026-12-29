---- MODULE WholeNameThatAsksForItself ----
\* A name of a LET that asks for itself in an ASSUME, and one beside it that prints: TLC works it out once.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
ASSUME TLCSet(5, 0)
A == LET q == Print("q", 2)
         RECURSIVE Z
         Z == IF TLCGet(5) = 0 THEN IF TLCSet(5, 1) THEN Z ELSE 0 ELSE q + q
     IN {i + Z : i \in 1..2}
ASSUME TLCSet(5, 0) /\ LET q == Print("in ASSUME", 2)
                         RECURSIVE Z
                         Z == IF TLCGet(5) = 0 THEN IF TLCSet(5, 1) THEN Z ELSE 0 ELSE q + q
                     IN \A i \in 1..2 : Z > i
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<IF TLCSet(5, 0) THEN A ELSE 0>>
====
