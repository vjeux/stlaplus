---- MODULE CoverageOfFairness ----
\* options: -coverage 1
\* `-coverage` says how often each expression was worked out, also those of a fairness condition: so none of their values may be kept.
EXTENDS Integers
VARIABLES n, s
Init == n = 0 /\ s = {1, 2}
Next == n < 3 /\ n' = n + 1 /\ s' = {x \in s : TRUE}
Spec == Init /\ [][Next]_<<n, s>> /\ WF_<<n, s>>(Next)
Prop == <>(n = 3)
====
