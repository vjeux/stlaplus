---- MODULE ViolatedAfterAnError ----
\* Safe can't be evaluated on the first way, and Good is violated on the second one, two steps later. With `-continue`, TLC prints both.
\* workers: 4 8
EXTENDS Integers, Sequences
VARIABLES x, w
Init == x = 0 /\ w \in 1..4
Next == x < 60 /\ x' = x + 1 /\ w' = w
Good == ~(x = 18 /\ w = 2)
Safe == x = 16 /\ w = 1 => Head(<<>>) = 1
====
