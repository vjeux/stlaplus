---- MODULE RecordThatAnotherWorkerSorts ----
\* workers: 8
\* compiler: -Dstla.sorts=slow
\* A set with one record belongs to its action, so all workers have the same record. Its names don't stand in TLC's order, so TLC sorts it where it stands: first the names, then the values. A definition that was asked for the value of such a record in the middle of that took it for another record, and gave the value for that one.
\* `-Dstla.sorts=slow` makes each such sort take long: then nearly every run was wrong, and without it one of 1,500.
EXTENDS Naturals, Sequences
VARIABLES x, y, got
First == [a |-> 0, b |-> 0]
Which(r) == IF \A k \in 1..60 : r.a + k > r.b + k THEN 1 ELSE IF r.a = r.b THEN 3 ELSE IF \A k \in 1..60 : r.a + k < r.b + k THEN 2 ELSE 4
On(r) == IF r.a < 0 THEN <<0, 0>> ELSE <<Which(r), Which(r)>>
Init == First.a = 0 /\ x = 0 /\ y \in 1..32 /\ got = <<2, 2, 1, 1>>
Next == \E i \in 1..200 : \E m \in {[b |-> i, a |-> i + 1]} :
          /\ x = 0
          /\ got' = On([a |-> i, b |-> i + 1]) \o On(m)
          /\ m # [a |-> 1, b |-> 0]
          /\ x' = i /\ y' = y
Right == got = <<2, 2, 1, 1>>
====
