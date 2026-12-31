---- MODULE OwnNoSets ----
EXTENDS Integers, OwnNone
\* java: OwnNone
\* A product of no sets has one member, and TLC never comes to an end with it: it makes a list of the members first, and says that there are too many. A quantifier doesn't need that list here, and found the member.
VARIABLE n
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ \E t \in Product(<<>>) : t = <<>>
====
