---- MODULE KeptUsed ----
\* What a specification does with sets that TLC keeps as they were written, when they are parts of a state: it goes through them, counts them, compares them, looks for a member, and applies operators to them. Some of their parts are not in order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, f, g, x
S == {3, 1, 2}
Init == n = 0 /\ f = {3, 1} \X {2, 1} /\ g \in {S \X S, {2, 1} \X {1, 2}, {1, 3} \X {1, 2}} /\ x = <<1, 1>>
Next ==
  /\ n < 6 /\ n' = n + 1
  /\ \/ \E e \in f : x' = e /\ f' = f \ {e} /\ g' = g
     \/ x \in g /\ f' = g /\ g' = {e \in g : e # x} /\ x' = x
     \/ f = g /\ f' = f \cup g /\ x' = <<3, 3>> /\ g' = g
     \/ Cardinality(f) = 4 /\ f \subseteq g /\ f' = f \cap (S \X {1}) /\ UNCHANGED <<g, x>>
Say == n < 5 \/ PrintT(<<n, f, g, x, x \in f, f = g, Cardinality(g)>>)
Small == Cardinality(f) < 9
====
