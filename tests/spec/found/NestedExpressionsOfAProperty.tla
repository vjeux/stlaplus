---- MODULE NestedExpressionsOfAProperty ----
\* After an error, TLC works everything out once more and lists the expressions that it was in. In Prop0, the condition for the first state is one of them, with all of its parts, although its value is known already.
EXTENDS Integers, TLC, TLCExt
VARIABLE n
Stop(v, c, k) == IF v = c THEN Assert(FALSE, ToString(k + v)) ELSE TRUE
Init == n = 0
One == n < 12 /\ n' = n + 2
Next == One
Spec == Init /\ [][Next]_n /\ WF_n(One /\ ((AssertError("no", Assert(FALSE, ToString(300 + n'))) \/ TRUE) /\ n % 2 = 1))
Prop0 == [](((IF n = 1 THEN Assert(FALSE, ToString(300 + n)) ELSE TRUE)) => <>(Stop(n, 2, 300)))
Prop1 == [](((IF n = 21 THEN Assert(FALSE, ToString(300 + n)) ELSE TRUE)) => <>(n # 3 \/ (IF n = 22 THEN Assert(FALSE, ToString(100 + n)) ELSE TRUE) \/ Assert(n < 99, ToString(300 + n))))
Shown == [n |-> n, s |-> {ToString(300 + n), ToString(100 + n), ToString(200 + n)}]
====
