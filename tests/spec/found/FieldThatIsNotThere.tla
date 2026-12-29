---- MODULE FieldThatIsNotThere ----
\* In the last state the record has no field with this name, and TLC fails. The names of its own fields come before that one and behind it.
\* compiler: -Dstla.compile.infer=false -Dstla.compile.first=0
EXTENDS Integers
VARIABLES n, r, a
Init == n = 0 /\ r = [b |-> 5, m |-> 6] /\ a = 0
Next == n < 6 /\ n' = n + 1 /\ r' = (IF n = 4 THEN [a |-> 1, z |-> 2] ELSE [a |-> n, m |-> n + 1, z |-> n]) /\ a' = r.m
====
