---- MODULE TypedModelValueInAList ----
\* A model value with a type can only be compared with those of its type and with those that have none. TLC compares it with the members from the left to the right, and stops where it can't.
EXTENDS Integers, TLC
CONSTANTS K, T, U
VARIABLE x
Is(v) == <<v \in {K, T}, v \notin {T, "a"}, v \in {K, "a", 1}>>
Init == x = T
Next == x' = x
Inv == PrintT(<<K \in {T, U}, T \in {T, U, 1}, T \in {K, T, "a"}>>) /\ PrintT(Is(x))
====
