---- MODULE KeptMembersOfAFilterThatDraws ----
\* The condition draws by chance, so each time that somebody goes through K it can have other members, and TLC takes the next numbers of its random generator.
EXTENDS Integers, TLC
VARIABLE x
K == {f \in [1..2 -> 1..5] : RandomElement(1..3) = 1}
ASSUME PrintT({f : f \in K})
ASSUME PrintT({f : f \in K})
Init == x = RandomElement(1..1000)
Next == UNCHANGED x
====
