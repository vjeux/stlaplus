---- MODULE OwnNullSet ----
EXTENDS Integers, Sequences, OwnNulls
\* java: OwnNulls
\* A set whose only member is a null. For TLC the null is the end of the set, so \E is FALSE. Here somebody took it for a member, and an error came that TLC doesn't have.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ (~ \E x \in Nothing(1) : x = 3)
====
