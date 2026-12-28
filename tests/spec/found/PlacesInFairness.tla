---- MODULE PlacesInFairness ----
\* A formula fails, and TLC evaluates everything once more to list the expressions that it comes to. What was known of ENABLED for this state must not be used then: the list would be shorter.
EXTENDS Integers, TLC, TLCExt
VARIABLE n
Stop(v, c, k) == IF v = c THEN Assert(FALSE, ToString(k + v)) ELSE TRUE
Init == n \in {0, 1, 2}
One == n < 17 /\ n' = (n + 5) % 23
Next == One
Spec == Init /\ [][Next]_n /\ WF_n(One /\ (n' # 16 \/ Assert(n < 99, ToString(100 + n)) \/ n' % 2 = 1))
Prop0 == <>((n < 90 \/ Assert(FALSE, ToString(100 + n))) /\ (AssertError("no", Assert(FALSE, ToString(100 + n))) \/ TRUE))
Prop1 == []((n > 8) => <>((IF n = 2 THEN Assert(FALSE, ToString(200 + n)) ELSE TRUE) /\ (ToString(n) # "77")))
Look == n < 5 \/ PrintT({ToString(100 + n), ToString(200 + n)})
Post == TLCGet("distinct") > 0 /\ PrintT({ToString(100 + 6), ToString(200 + 6)})
Few == n < 15
====
