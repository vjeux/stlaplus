------------------------------- MODULE CrewMC -------------------------------
EXTENDS Crew
\* All graphs with three nodes in which everything can be reached. When two workers search there, all nodes are known, so nobody ever wants the same place at the same time.
Small == {g \in [Node -> SUBSET Node] : Reach(g, {1}) = Node}
\* Five nodes: two workers can find the same new one, or two that want the same place, and the table has to grow during a phase.
Races == {g \in {<< {2, 3}, a, b, c, d >> : a \in {{4}, {4, 5}}, b \in {{4}, {5}, {4, 5}}, c \in SUBSET {5}, d \in SUBSET {2, 4}} : Reach(g, {1}) = Node}

Half == Cardinality(InTable) <= Most
Monitor == waiting \subseteq 1 .. joined /\ active <= joined /\ idle >= Cardinality(waiting \ (IF pc[1] = "Woken" THEN {1} ELSE {}))
Finished == (\A x \in ProcSet : pc[x] = "Done") =>
  /\ {row[r] : r \in InTable} = Reach(graph, {1}) /\ Cardinality(InTable) = Cardinality(Reach(graph, {1}))
  /\ states = Cardinality(InTable) /\ done = states /\ list = << >>
  /\ \A n \in Node : times[n] = IF n \in Reach(graph, {1}) THEN 1 ELSE 0
  /\ Sum(degree, Node) = states - 1
=============================================================================
