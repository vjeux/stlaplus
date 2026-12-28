---- MODULE AssertTextThatIsMade ----
\* The conditions of the Asserts hold, but TLC makes their texts all the same: those about the steps of a state first, and then the one about the state. Strings are in the order in which they were made, and the invariant prints a set of them.
EXTENDS Integers, TLC
VARIABLE n
Init == n = 0
Next == n < 40 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(n < 40 /\ Assert(n < 99, ToString(100 + n)) /\ n' = n + 1)
Prop == <>[](Assert(n < 99, ToString(200 + n)) /\ n > 3)
Look == n < 2 \/ PrintT({ToString(198 + n), ToString(98 + n)})
====
