---- MODULE AskedByJavaOutside ----
\* The same expressions where no instance has put anything in place of a variable, or the ENABLED stands outside of the instance: there the code can answer.
EXTENDS Integers, Sequences, TLC, Bags
VARIABLES v, w, n, out
J == INSTANCE AskedByJavaInst WITH v <- w, w <- v
SomeSeq(q) == SelectSeq(<<0, 1, 2, 5, 6>>, LAMBDA p : p = q)
E(i, j) == ENABLED (v' = i /\ w' = j /\ n' = 0 /\ out' = 0 /\ UNCHANGED SelectSeq(<<0, 1, 2, 5, 6>>, LAMBDA q : q = v))
G(i, j) == ENABLED (v' = i /\ w' = j /\ n' = 0 /\ out' = 0 /\ UNCHANGED SelectSeq(<<0, 1, 2, 5, 6>>, J!Is))
K(i, j) == ENABLED (v' = i /\ w' = j /\ n' = 0 /\ out' = 0 /\ SomeSeq(v)' = SomeSeq(w))
Init == v \in {5, 1} /\ w \in {2, 0} /\ n = 0 /\ out = TRUE
Next == n < 60 /\ n' = n + 1 /\ v' = (v + 1) % 6 /\ w' = (w + v) % 6 /\ out' = <<E(n % 6, w), E(v, n % 6), G(n % 6, w), G(v, n % 6), K(n % 6, w), K(w, v)>>
====
