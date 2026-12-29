---- MODULE KeptMembersThatWarn ----
\* TLC prints its first warning a second time when it comes back, without the line about -nowarning. This filter warns once each time that somebody goes through it, so the second quantifier has to go through it again.
\* warnings
EXTENDS Integers, TLC
VARIABLE x
K == {f \in [1..1 -> 1..1] : [f EXCEPT ![3] = 1] = f}
ASSUME \A f \in K : TRUE
ASSUME PrintT("first")
ASSUME \A f \in K : TRUE
ASSUME PrintT("second")
Init == x = 0
Next == UNCHANGED x
====
