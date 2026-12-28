---- MODULE MemberThatCannotBeCompared ----
\* The same with a set that TLC does not list: [{"a"} -> {}] has no member, so there is no next state with it. But in <<Next>>_vars TLC looks whether the next state is in it, and compares the domain 1..2 with {"a"}.
EXTENDS Integers
VARIABLES f, n
vars == <<f, n>>
Init == f = [i \in 1..2 |-> 0] /\ n = 0
Odd == n = 4 /\ f' \in [{"a"} -> {}] /\ n' = n + 1
Step == n < 9 /\ n' = n + 1 /\ f' = [f EXCEPT ![1] = n]
Next == Odd \/ Step
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Prop == <>(n = 9)
====
