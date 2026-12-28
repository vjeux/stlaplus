---- MODULE AssertTextAtTheLastState ----
\* The search ends with the invariant at a state that has several next states. TLC still puts it into its graph: it evaluates the fairness for all steps first, and then the predicate of `Prop` for all next states. The first error is the one about the step.
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 40 /\ n' \in (IF n < 30 THEN {n + 1} ELSE 31..38)
Spec == Init /\ [][Next]_n /\ WF_n(Next /\ (IF n' = 34 THEN Assert(FALSE, ToString(100 + n)) ELSE TRUE))
Prop == (n = 3) ~> ((IF n > 30 THEN Assert(FALSE, ToString(200 + n)) ELSE TRUE) /\ n > 3)
Small == n < 31
Post == TLCGet("distinct") > 0 /\ PrintT({ToString(k) : k \in {130} \cup 231..238})
====
