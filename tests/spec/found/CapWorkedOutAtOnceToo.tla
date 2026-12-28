---- MODULE CapWorkedOutAtOnceToo ----
\* TLC works S \cap T out at once if one of the two has a list, and fails if it can't look for a member of that one in the other. Else it keeps it as it was written, and nobody notices.
EXTENDS Integers
VARIABLES n, v
First(t) == t[1]
Init == n = 0 /\ v = 0
Next == n < 7 /\ n' = n + 1 /\ v' = First(<<n, (IF n < 5 THEN SUBSET {{n}} ELSE {SUBSET {1}}) \cap (SUBSET {1, 2})>>)
====
