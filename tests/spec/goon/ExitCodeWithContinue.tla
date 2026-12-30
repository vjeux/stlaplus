---- MODULE ExitCodeWithContinue ----
\* An error on one way, and a deadlock on two others in the next step. The exit code is that of the error: its worker sets it once more when it ends, and in TLC those that still wait to print something get that right first.
\* workers: 4 8
EXTENDS Integers, Sequences
VARIABLES x, w
Init == x = 0 /\ w \in 1..3
Next == x < 8 /\ x' = x + 1 /\ w' = w
Safe == x = 8 /\ w = 1 => Head(<<>>) = 1
====
