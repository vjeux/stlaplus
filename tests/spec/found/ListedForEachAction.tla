---- MODULE ListedForEachAction ----
\* Four actions go through the same set of 343 functions, which TLC keeps as it was written, with a UNION in it. The compiler listed it for each action, and for each way of writing it. Now it keeps the list. The first member and the last one count in each of the actions, and the states come in TLC's order.
\* compiler: -Dstla.compile.first=0
EXTENDS Integers, Sequences, FiniteSets
VARIABLES v, g
S == [1..3 -> UNION {[1..n -> 1..2] : n \in 0..2}]
Init == v = 0 /\ g = <<>>
One == v = 0 /\ v' = 1 /\ g' \in S /\ g'[1] = g'[2] /\ Len(g'[3]) # 1
Two == v = 1 /\ v' = 2 /\ g' \in S /\ g'[1] = g[3] /\ g'[2] = g[1] /\ Len(g'[3]) >= Len(g[1])
Three == v = 2 /\ v' = 3 /\ g' \in S /\ g'[1] = g[3] /\ g'[2] = g[2] /\ (g'[3] = <<2, 2>> \/ g'[3] = <<>>)
Next == One \/ Two \/ Three \/ (v = 3 /\ v' = 4 /\ g' \in S /\ Cardinality(S) = 343 /\ g'[1] = g[2] /\ g'[2] = g[1] /\ g'[3] \in {g[1], g[3]})
====
