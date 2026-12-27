---- MODULE ComeAgainLate ----
\* All states come twice, the second time long after the table has grown. They count, but they are not new.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Init == ((x \in 0..99 /\ y \in 0..99) \/ (x \in 0..99 /\ y \in 0..99)) /\ z \in 0..1
Next == FALSE /\ UNCHANGED <<x, y, z>>
====
