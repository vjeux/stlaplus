---- MODULE KeptText ----
\* A set that TLC keeps as it was written also looks like that in a text, if it is large: SUBSET S from seven members of S on, and the others from 2,000 members on. The small ones look like a list. In the states the sets stand alone, in a tuple, in a record and in a set.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g, h
Init == n = 0 /\ f = SUBSET (1..7) /\ g = <<[1..2 -> 1..50], {2, 1} \X {3}>> /\ h = [s |-> [b : 1..60, a : 1..60], t |-> {{1, 2} \X {1}}]
Next == n < 9 /\ n' = n + 1 /\ (IF n % 3 = 1 THEN f' = g[1] /\ g' = <<f, h.s>> /\ h' = [h EXCEPT !.s = g[2]] ELSE UNCHANGED <<f, g, h>>)
Say == PrintT(<<n, ToString(f), Cardinality(g[1]), g, h>>)
====
