---- MODULE AssertErrorCatchesTheText ----
\* AssertError catches the errors, so the run goes on after the texts were made.
EXTENDS Integers, TLC, TLCExt
VARIABLE n
Init == n = 0
Next == n < 40 /\ n' = n + 1
Spec == Init /\ [][Next]_n /\ WF_n(n < 40 /\ (AssertError("no", Assert(FALSE, ToString(100 + n))) \/ TRUE) /\ n' = n + 1)
Prop == <>[]((AssertError("no", Assert(FALSE, ToString(200 + n))) \/ TRUE) /\ n > 3)
Look == n < 2 \/ PrintT({ToString(198 + n), ToString(98 + n)})
====
