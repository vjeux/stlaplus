---- MODULE ImpliedStart ----
\* A property that says something about the initial states: one of many breaks it.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES x, y, z
Init == x \in 0..99 /\ y \in 0..9 /\ z = 0
Small == x + y < 107 /\ [][z = 0]_z
Next == FALSE /\ UNCHANGED <<x, y, z>>
====
