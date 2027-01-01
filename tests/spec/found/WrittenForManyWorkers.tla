---- MODULE WrittenForManyWorkers ----
\* workers: 8
\* compiler: -Dstla.sorts=slow
\* All workers have the same record, and some sort it while others read its fields, change it, or write it as a text. Nobody may find a field with the value of another one.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
First == [aa |-> 0, bb |-> 0, cc |-> 0]
Right == out = <<2, 1, 3, 1, 7, 3>>
Init == First.aa = 0 /\ x = 0 /\ y \in 1..16 /\ out = <<2, 1, 3, 1, 7, 3>>
Next == \E i \in 1..40 : \E m \in {[cc |-> 3, aa |-> 2, bb |-> [bb |-> 1, aa |-> 7]]} :
          /\ x = 0 /\ LET e == [m EXCEPT !.bb.bb = 1] s == IF (i + y) % 3 = 0 THEN m = [aa |-> 2, bb |-> [aa |-> 7, bb |-> 1], cc |-> i] ELSE TRUE IN out' = <<m.aa, m.bb.bb, m.cc, e.bb.bb, IF s THEN m.bb.aa ELSE e.bb.aa, e.cc>>
          /\ x' = i /\ y' = y
====
