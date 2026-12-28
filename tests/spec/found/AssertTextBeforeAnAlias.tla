---- MODULE AssertTextBeforeAnAlias ----
\* Two predicates fail in the same state. TLC evaluates the one about the step first and ends there, so it makes only one of the two strings before it evaluates the ALIAS.
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 40 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(n < 40 /\ (IF n = 30 THEN Assert(FALSE, ToString(100 + n)) ELSE TRUE) /\ n' = n + 1)
Prop == <>[]((IF n = 30 THEN Assert(FALSE, ToString(200 + n)) ELSE TRUE) /\ n > 3)
Shown == [n |-> n, s |-> {ToString(200 + n), ToString(100 + n)}]
====
