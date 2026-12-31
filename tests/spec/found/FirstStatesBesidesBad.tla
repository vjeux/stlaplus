---- MODULE FirstStatesBesidesBad ----
(* 3,600 initial states, and the invariant does not hold for one of them. Several threads look at them. For this one the test needs an answer of TLC's evaluator, because s has a value of its own in each state: until it is there, nobody may take it that the invariant holds. There is no second one: as soon as somebody notices any, TLC makes all of them again and finds
   the first one itself. *)
EXTENDS Integers, Sequences, FiniteSets
\* compiler: -Dstla.compile.crew=4 -Dstla.compile.start.each=3 -Dstla.compile.crew.order=true
VARIABLES a, b, s
Init == a \in 0..59 /\ b \in 0..59 /\ s = [i \in 1..(a % 5) |-> {i, 100 * a + b}]
Next == UNCHANGED <<a, b, s>>
Fine == a = 31 /\ b = 17 => Cardinality(UNION {s[i] : i \in DOMAIN s}) > 4
====
