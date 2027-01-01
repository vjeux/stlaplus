---- MODULE NestedWithMembersTakenOut ----
EXTENDS Integers
\* The same for a set from which one member after the other is taken out.
VARIABLES n, v
Init == n = 0 /\ v = SUBSET {1, 2}
Next == n < 1500 /\ n' = n + 1 /\ v' = (v \ {{n}}) \cup {{n % 5}}
====
