---- MODULE AssertTextBeforeAPostCondition ----
\* The search ends at the invariant. TLC still puts that state into the graph, and there two predicates fail: the one about the step first. The POSTCONDITION prints both strings. (TLCGet keeps TLC from evaluating it at the start.)
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 40 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(n < 40 /\ (IF n = 30 THEN Assert(FALSE, ToString(100 + n)) ELSE TRUE) /\ n' = n + 1)
Prop == <>[]((IF n = 30 THEN Assert(FALSE, ToString(200 + n)) ELSE TRUE) /\ n > 3)
Small == n < 31
Post == TLCGet("distinct") > 0 /\ PrintT({ToString(230), ToString(130)})
====
