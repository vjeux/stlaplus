---- MODULE MC2 ----
EXTENDS Store
All == [Node -> SUBSET Node]
\* Everything can be reached, and the numbers say in which order: enough for the shape of a graph.
Some == {g \in All : Reach(g, {1}) = Node}
Consistent == mode = "over" =>
  /\ {row[r].node : r \in InTable} = Reach(graph, {1})
  /\ Cardinality(InTable) = Cardinality(Reach(graph, {1}))
  /\ \A r \in InTable : row[r].level = Distance(graph, row[r].node) /\ (r > 1 => row[r].node \in graph[row[row[r].from].node] /\ row[row[r].from].level = row[r].level - 1)
  /\ \A n \in Node : times[n] = IF n \in Reach(graph, {1}) THEN 1 ELSE 0
Finished == (\A p \in ProcSet : pc[p] = "Done") =>
  /\ mode = "left" => set = Reach(graph, {1}) /\ queue = << >>
  /\ \A n \in Node : times[n] = IF n \in Reach(graph, {1}) THEN 1 ELSE 0
  /\ running = 0 /\ busy = 0
Alone == moving => running = 1
Counts == running >= 0 /\ busy >= running
====
