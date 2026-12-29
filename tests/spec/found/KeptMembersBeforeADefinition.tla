---- MODULE KeptMembersBeforeADefinition ----
\* A goes through K before Late has a value. Then ToString shows the function as it was made, and later on sorted. So the members of K are other ones when the assumption looks at them.
EXTENDS Integers, TLC
VARIABLE x
RECURSIVE R(_)
K == {f \in [1..2 -> 1..2] : R(f)}
A == \A f \in K : TRUE
Late == ("b" :> 1) @@ ("a" :> 2)
R(f) == f[1] = 1 /\ ToString(Late) = "[b |-> 1, a |-> 2]"
ASSUME PrintT(<<"some", \E f \in K : TRUE>>)
Init == x = 0
Next == UNCHANGED x
====
