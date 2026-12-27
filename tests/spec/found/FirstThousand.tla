---- MODULE FirstThousand ----
\* compiler: -Dstla.compile.infer=false
\* Many states that are only there once. Each of them has to be there at the end, also those from before the table and the rows had to grow. The invariant fails for one of the first of them if it is not looked at.
EXTENDS Integers
VARIABLES a, b
Init == a \in 0..39 /\ b \in 0..99
Next == FALSE /\ UNCHANGED <<a, b>>
====
