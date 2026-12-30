---- MODULE FailsBeforeItIsViolated ----
\* The invariant can't be evaluated for a next state of the second state that a worker takes, and is violated some steps later, on another way. TLC has reported the error long before that.
EXTENDS Integers, Sequences
VARIABLES n, k
Init == n = 0 /\ k = 0
Next == n < 8 /\ n' = n + 1 /\ k' \in {k, n}
Inv == (n = 2 /\ k = 1 => Head(<<>>) = 1) /\ ~(n = 7 /\ k = 3)
====
