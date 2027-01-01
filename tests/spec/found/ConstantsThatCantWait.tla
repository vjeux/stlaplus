---- MODULE ConstantsThatCantWait ----
\* As in ConstantsOnDemand, but TLC can't sort these tables, because two members of a set can't be compared. It leaves such a definition without a value and says nothing, until a state asks for it: then it works it out there, and the error belongs to that place. So they must not wait for their value (`Plain.HARD`).
EXTENDS Naturals, Sequences, TLC
VARIABLE x
Kinds == <<{1, "a"}, 1>>
Fields == [a |-> {[k |-> 1], [k |-> "b"]}, b |-> 2]
Empty == <<{<<>>, 3, 4}, 3>>
Deep == {<<<<<<<<<<<<<<<<<<<<<<<<1>>>>>>>>>>>>>>>>>>>>>>>>, <<<<<<<<<<<<<<<<<<<<<<<<"a">>>>>>>>>>>>>>>>>>>>>>>>}
Lists == <<{<<1, 2>>, <<1, "a">>}, 5>>
\* Each of these has members that are nearly of one kind: lists of numbers and of strings, a list and a set, a set and a record, and two lists that only end with the same kind.
Ones == <<{<<1>>, <<"a">>}, 6>>
Forms == <<{<<1>>, {1}}, 7>>
Named == <<{{1}, [k |-> 1]}, 8>>
Ends == <<{<<1, "a">>, <<"b", "a">>}, 9>>
Ask(n) == CASE n = 1 -> Kinds[2] [] n = 2 -> Fields.b [] n = 3 -> Empty[2] [] n = 4 -> Lists[2] [] n = 5 -> Ones[2] [] n = 6 -> Forms[2] [] n = 7 -> Named[2] [] n = 8 -> Ends[2] [] OTHER -> 0
Init == x = 0
Next == x < 9 /\ x' = x + 1 /\ PrintT(<<x', Ask(x')>>) /\ (x' = 9 => PrintT(Deep))
====
