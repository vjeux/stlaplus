---- MODULE ListedInAnotherBranch ----
EXTENDS Naturals, Sequences
VARIABLES n, o
Init == n = 0 /\ o = 0
Next == n < 14 /\ n' = n + 1 /\
  (LET f == [a \in {}, b \in {1} |-> 1] IN
     (o' = 1 /\ (f = f \/ TRUE)) \/ (o' = 2 /\ (n > 8 => (<<f>>[1] \in Seq(Nat) \/ TRUE))))
====
