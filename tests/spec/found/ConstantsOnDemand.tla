---- MODULE ConstantsOnDemand ----
\* tlc: -workers 2
\* TLC works out each constant definition before it begins. A table that is plain data gets its value here when somebody asks for it (`tlc2.tool.impl.Later`): the evaluator, a configuration, an operator that gets it as an argument, a LET, an instance, a temporal property. All of them have to get the same value, sorted.
EXTENDS Naturals, Sequences, FiniteSets, TLC
CONSTANTS C, D
VARIABLES x, seen
\* Nobody asks for these, or only for one of them.
Unused == <<[b |-> 2, a |-> {3, 1, 2}], "s", 7>>
\* Its members can't be compared, so TLC can't sort it, and the definition has no value of its own. Nobody hears of it as long as nobody asks.
Broken == <<{1, "a", <<2, 3>>}, {TRUE, 5}>>
\* These can be compared, although they are not of one kind in this sense.
Mixed == {<<>>, <<1>>, <<1, 2>>}
Records == {[b |-> 2, a |-> 1], [a |-> 1, b |-> 2], [a |-> 0, b |-> 5]}
Table == <<[k |-> 3, l |-> {"b", "a"}], [k |-> 1, l |-> {}], [k |-> 2, l |-> {"c", "a", "b"}]>>
Names == {"zeta", "alpha", "beta", "alpha"}
Nested == {{3, 1}, {2}, {}, {1, 3}}
Shown == <<TRUE, {FALSE, TRUE}, {{2, 1}, {1, 2}}>>
Chosen == <<{3, 2, 1}, {5, 4}>>
\* As many brackets as somebody looks at who wants to know whether a value can still change (`Itself.settled`), and one more.
Deep == <<<<<<<<<<<<<<{1}>>>>>>>>>>>>>>
Deeper == <<<<<<<<<<<<<<<<{1}>>>>>>>>>>>>>>>>
\* The compiler doesn't take a string with such a letter.
Wide == <<"Ω", "b">>
Goal == [done |-> {4, 3, 2, 1, 0}]
One == INSTANCE ConstantsOnDemandInst WITH P <- Table
At(t, i) == t[i]
Init == x = 0 /\ seen = {}
Next == /\ x < 4
        /\ x' = x + 1
        /\ seen' = seen \cup CASE x = 0 -> At(Table, 3).l
                               [] x = 1 -> LET t == Names IN {n \in t : n # "beta"}
                               [] x = 2 -> UNION {{ToString(e)} : e \in Nested}
                               [] OTHER -> {ToString(C), ToString(D), ToString(Shown), ToString(One!Last)}
        /\ PrintT(<<x, TLCEval(Table)[(x' % 3) + 1], Mixed, Cardinality(Records)>>)
Spec == Init /\ [][Next]_<<x, seen>> /\ WF_<<x, seen>>(Next)
Inv == Len(Deep) = Len(Deeper) /\ x \in Goal.done /\ Wide[2] = "b" /\ Cardinality(seen) < 20
Ends == <>(Cardinality(Chosen[1]) = 3 /\ x = CHOOSE m \in Goal.done : \A n \in Goal.done : n <= m)
====
