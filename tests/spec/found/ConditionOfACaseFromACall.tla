---- MODULE ConditionOfACaseFromACall ----
\* The error names the place of `v` in the CASE, and not the one of the argument at the call.
EXTENDS Integers
VARIABLE x
Says(v) == CASE v -> 1 [] OTHER -> 2
Init == x = 0
Next == x' = IF x = 20 THEN Says(x) ELSE x + 1
====
