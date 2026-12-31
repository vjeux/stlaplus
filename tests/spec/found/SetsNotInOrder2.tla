---- MODULE SetsNotInOrder2 ----
\* The set is there already when somebody asks whether it's empty, but nobody has sorted it yet: in a sequence and in a record of which something else was asked for before.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
Many(k, j) == {k + 3, k, k + 1, IF k = j THEN "a" ELSE k + 9}
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = LET q == <<Many(n, 4), n>> r == [s |-> Many(n, 3), k |-> n] IN <<IF r.k = n /\ r.s # {} THEN 1 ELSE 2, IF q[2] = n /\ q[1] = {} THEN 1 ELSE 2, r.k = n => r.s = {}>>
====
