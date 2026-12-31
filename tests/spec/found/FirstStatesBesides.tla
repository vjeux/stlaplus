---- MODULE FirstStatesBesides ----
(* 3,584 initial states, some of them outside of the constraint. Several threads look at them, a few at a time, before they get their places. The invariants hold everywhere. For some states a test needs an answer of TLC's evaluator (the set in Held). *)
EXTENDS Integers, FiniteSets
\* compiler: -Dstla.compile.crew=4 -Dstla.compile.start.each=3 -Dstla.compile.crew.order=true
VARIABLES a, b, s
Init == a \in 0..29 /\ b \in 0..29 /\ s \in SUBSET {1, 2} /\ (a = b \/ b # 7 \/ a > 3)
Next == a > 0 /\ a' = a - 1 /\ UNCHANGED <<b, s>>
Inside == a + b < 50 /\ (a = 12 => Cardinality(s) < 2)
Fine == a - b < 30 /\ s \subseteq 1..2
Held == \E x \in SUBSET (0..3) : Cardinality(x) = (a + b) % 5
====
