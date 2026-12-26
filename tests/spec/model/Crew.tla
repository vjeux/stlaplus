-------------------------------- MODULE Crew --------------------------------
(***************************************************************************)
(* How several workers search together on the rows of the store, see       *)
(* `spec/stla/spec/Crew.java`.  Worker 1 is the thread that has the store. *)
(* It does states alone, or it begins a phase, and others join it.  A      *)
(* phase ends when nothing is left, when the table has no room for more,   *)
(* when TLC has to look at a state that a worker has begun with, or when   *)
(* somebody wants all workers to stop.                                     *)
(*                                                                         *)
(* During a phase, a place of the table changes only once, from empty to   *)
(* the number of a row, and in one step (compare and swap).  Everything    *)
(* about the states that wait happens in one monitor, with the `wait` and  *)
(* `notify` of Java: a thread that waits goes on only after somebody has   *)
(* woken it, so a signal that is missing shows as a deadlock.              *)
(***************************************************************************)
EXTENDS Naturals, Sequences, FiniteSets, TLC

CONSTANTS Worker,   \* 1 .. some number
          Node,     \* 1 .. some number; the search begins at 1
          Graphs,   \* the graphs to look at, functions from nodes to sets of nodes
          Asks,     \* so often does TLC have to look at a state in the middle of a phase
          Stops     \* so often does somebody want the workers to stop

Min(a, b) == IF a < b THEN a ELSE b
RECURSIVE Reach(_, _)
Reach(g, s) == LET t == s \cup (UNION {g[n] : n \in s}) IN IF t = s THEN s ELSE Reach(g, t)
RECURSIVE Sum(_, _)
Sum(f, s) == IF s = {} THEN 0 ELSE LET x == CHOOSE x \in s : TRUE IN f[x] + Sum(f, s \ {x})
RECURSIVE Concat(_, _)
Concat(f, s) == IF s = {} THEN << >> ELSE LET x == CHOOSE x \in s : \A y \in s : x <= y IN f[x] \o Concat(f, s \ {x})
Range(s) == {s[i] : i \in 1 .. Len(s)}

\* The nodes from 4 on want the same place. A table with twice as many places has all rows of the old one.
Hash(n, places) == IF n > 3 THEN 0 ELSE n % places
RECURSIVE Free(_, _, _)
Free(t, p, places) == IF t[p] = 0 THEN p ELSE Free(t, (p + 1) % places, places)
RECURSIVE Fill(_, _, _, _)
Fill(t, rows, row, places) == IF rows = {} THEN t ELSE LET r == CHOOSE r \in rows : TRUE IN Fill([t EXCEPT ![Free(t, Hash(row[r], places), places)] = r], rows \ {r}, row, places)

(* --algorithm Crew {
variables
  graph \in Graphs,
  \* The node of each row; the table, of which at most half may be full; the rows of states that wait.
  row = << 1 >>, places = 2, table = [p \in {0, 1} |-> IF p = Hash(1, 2) THEN 1 ELSE 0], list = << 1 >>,
  \* The states that the workers have told of, how many of them are done, and how many places are given away.
  states = 1, done = 0, given = 1,
  \* A phase: whether there is one, and whether it ends; the workers in it, those that are not through with it, and those with nothing to do.
  busy = FALSE, ending = FALSE, joined = 0, active = 0, idle = 0,
  \* The threads that wait in the monitor, and the helpers that are called.
  waiting = {}, called = {}, over = FALSE,
  \* What a worker could not do; and the states that TLC has to look at, with the number of new states that were found from them before.
  undone = [w \in Worker |-> << >>], begun = {},
  \* Somebody wants the workers to stop; the store does nothing now.
  wanted = FALSE, still = FALSE, asks = 0,
  \* For the properties: how often the next states of each node were made, and how many new ones were counted for it.
  times = [n \in Node |-> 0], degree = [n \in Node |-> 0];

define {
  InTable == {table[p] : p \in 0 .. places - 1} \ {0}
  Most == places \div 2
}

\* The monitor's `notify`, so many times.
macro notify(times_) {
  with (s \in {x \in SUBSET waiting : Cardinality(x) = Min(times_, Cardinality(waiting))}) { waiting := waiting \ s; };
}

process (w \in Worker)
variables cur = 0, rest = {}, node = 0, at = 0, place = 0, new = << >>, fresh = 0, credit = 0, had = 0;
{
Begin:
  if (self # 1) { goto Help; };
  \* ------------------------------------------------------------- the store
Alone:
  while (list # << >>) {
    still := TRUE;
  Stopped:
    await ~wanted; still := FALSE;
  Choose:
    \* The table grows while nobody else looks at it. For one state alone, there has to be room for its next states.
    if (states + Cardinality(graph[row[Head(list)]]) > Most) {
      table := Fill([x \in 0 .. 2 * places - 1 |-> 0], InTable, row, 2 * places); places := 2 * places; goto Choose;
    }
    else {
      either {
        \* One state, by the store or by TLC. Another worker can have begun with it.
        cur := Head(list); list := Tail(list); rest := graph[row[cur]];
        with (b = {x \in begun : x[1] = cur}) { had := IF b = {} THEN 0 ELSE (CHOOSE x \in b : TRUE)[2]; begun := begun \ b; };
      One:
        with (found = {n \in rest : \A r \in InTable : row[r] # n}) {
          with (l = CHOOSE l \in [1 .. Cardinality(found) -> found] : Range(l) = found) {
            row := row \o l; list := list \o [i \in 1 .. Len(l) |-> Len(row) - Len(l) + i];
            table := Fill(table, (Len(row) - Len(l) + 1) .. Len(row), row, places);
            states := states + Len(l); degree[row[cur]] := degree[row[cur]] + had + Len(l);
          };
        };
        done := done + 1; times[row[cur]] := times[row[cur]] + 1; rest := {}; cur := 0; goto Alone;
      }
      or {
        \* A phase, unless there is something that TLC has to do first.
        await begun = {};
        busy := TRUE; ending := FALSE; joined := 1; active := 1; idle := 0; given := states; credit := 0; goto Take;
      };
    };
  Collect:
    \* All others are through with the phase. What TLC has to do comes first.
    assert waiting = {} /\ active = 0;
    with (all = Concat(undone, Worker)) { list := SelectSeq(all, LAMBDA r : \E x \in begun : x[1] = r) \o SelectSeq(all, LAMBDA r : \A x \in begun : x[1] # r) \o list; }; undone := [x \in Worker |-> << >>]; busy := FALSE;
  Check:
    assert Len(list) = states - done /\ Cardinality(InTable) = states /\ states <= Most;
  };
  over := TRUE; goto Done;
  \* ------------------------------------------------------------- a helper waits for its call
Help:
  await self \in called \/ over;
  if (self \notin called) { goto Done; } else { called := called \ {self}; credit := 0; };
  \* ------------------------------------------------------------- the monitor: what is found goes in, the next state comes out
Take:
  states := states + fresh; credit := credit - fresh; fresh := 0;
Loop:
  if (ending) { list := list \o new; new := << >>; goto Leave; }
  else if (list # << >>) {
    \* New states can stay with the worker as long as nobody waits for them.
    with (keep \in IF idle = 0 THEN BOOLEAN ELSE {FALSE}) {
      with (all = IF keep THEN list ELSE list \o new) {
        cur := Head(all); list := Tail(all);
        \* If enough waits, another worker comes. How much is enough makes no difference here.
        with (more \in IF joined < Cardinality(Worker) /\ idle = 0 /\ Len(all) > 1 THEN BOOLEAN ELSE {FALSE}) {
          if (more) { joined := joined + 1; active := active + 1; called := called \cup {joined}; };
        };
      };
      if (~keep) { if (idle > 0) { notify(Min(idle, Len(new))); }; new := << >>; };
    };
  }
  else if (new # << >>) { list := new; if (idle > 0) { notify(Min(idle, Len(new))); }; new := << >>; goto Loop; }
  else if (idle = active - 1) { ending := TRUE; waiting := {}; goto Leave; }
  else {
    idle := idle + 1; waiting := waiting \cup {self};
  Sleep:
    await self \notin waiting; idle := idle - 1; goto Loop;
  };
  \* ------------------------------------------------------------- room for all next states, before the first one is looked for
Room:
  rest := graph[row[cur]]; had := 0;
  with (k = fresh + Cardinality(graph[row[cur]])) {
    if (ending) { undone[self] := << cur >>; goto Take; }
    else if (k > credit) {
      if (given + k - credit > Most) { ending := TRUE; waiting := {}; undone[self] := << cur >>; goto Take; }
      else { given := given + k - credit; credit := k; };
    };
  };
  \* ------------------------------------------------------------- one next state after the other
Each:
  while (rest # {}) {
    with (n \in rest) { node := n; };
    either { skip; }
    or {
      \* TLC has to look at this one: the phase ends, and nothing of this next state has happened.
      await asks < Asks; asks := asks + 1; ending := TRUE; waiting := {}; undone[self] := << cur >>; begun := begun \cup {<< cur, had >>}; goto Take;
    };
  Look:
    rest := rest \ {node}; at := Hash(node, places);
    if (place = 0) { row := Append(row, node); place := Len(row); } else { row[place] := node; };
  Probe:
    if (table[at] = 0) {
    Swap:
      if (table[at] = 0) { table[at] := place; new := Append(new, place); fresh := fresh + 1; had := had + 1; place := 0; }
      else { goto Probe; };
    }
    else if (row[table[at]] # node) { at := (at + 1) % places; goto Probe; };
  };
  done := done + 1; times[row[cur]] := times[row[cur]] + 1; degree[row[cur]] := degree[row[cur]] + had; cur := 0;
  goto Take;
  \* ------------------------------------------------------------- the end of a phase
Leave:
  active := active - 1; if (active = 0) { waiting := {}; };
  if (self # 1) { goto Help; };
Last:
  if (active = 0) { goto Collect; } else { waiting := waiting \cup {1}; };
Woken:
  await 1 \notin waiting; goto Last;
}

\* TLC's main thread, or a time limit.
process (main = 0)
variables stops = 0;
{
Main:
  while (stops < Stops) {
    stops := stops + 1; wanted := TRUE; if (busy /\ ~ending) { ending := TRUE; waiting := {}; };
  Still:
    await still \/ over;
    \* Whoever goes on from here finds everything.
    assert LET known == {row[r] : r \in InTable}  open == {row[r] : r \in Range(list)} IN open \subseteq known /\ \A n \in known \ open : graph[n] \subseteq known;
    wanted := FALSE;
  };
}
} *)
\* BEGIN TRANSLATION (chksum(pcal) = "447f836c" /\ chksum(tla) = "8c6ce499")
VARIABLES pc, graph, row, places, table, list, states, done, given, busy, 
          ending, joined, active, idle, waiting, called, over, undone, begun, 
          wanted, still, asks, times, degree

(* define statement *)
InTable == {table[p] : p \in 0 .. places - 1} \ {0}
Most == places \div 2

VARIABLES cur, rest, node, at, place, new, fresh, credit, had, stops

vars == << pc, graph, row, places, table, list, states, done, given, busy, 
           ending, joined, active, idle, waiting, called, over, undone, begun, 
           wanted, still, asks, times, degree, cur, rest, node, at, place, 
           new, fresh, credit, had, stops >>

ProcSet == (Worker) \cup {0}

Init == (* Global variables *)
        /\ graph \in Graphs
        /\ row = << 1 >>
        /\ places = 2
        /\ table = [p \in {0, 1} |-> IF p = Hash(1, 2) THEN 1 ELSE 0]
        /\ list = << 1 >>
        /\ states = 1
        /\ done = 0
        /\ given = 1
        /\ busy = FALSE
        /\ ending = FALSE
        /\ joined = 0
        /\ active = 0
        /\ idle = 0
        /\ waiting = {}
        /\ called = {}
        /\ over = FALSE
        /\ undone = [w \in Worker |-> << >>]
        /\ begun = {}
        /\ wanted = FALSE
        /\ still = FALSE
        /\ asks = 0
        /\ times = [n \in Node |-> 0]
        /\ degree = [n \in Node |-> 0]
        (* Process w *)
        /\ cur = [self \in Worker |-> 0]
        /\ rest = [self \in Worker |-> {}]
        /\ node = [self \in Worker |-> 0]
        /\ at = [self \in Worker |-> 0]
        /\ place = [self \in Worker |-> 0]
        /\ new = [self \in Worker |-> << >>]
        /\ fresh = [self \in Worker |-> 0]
        /\ credit = [self \in Worker |-> 0]
        /\ had = [self \in Worker |-> 0]
        (* Process main *)
        /\ stops = 0
        /\ pc = [self \in ProcSet |-> CASE self \in Worker -> "Begin"
                                        [] self = 0 -> "Main"]

Begin(self) == /\ pc[self] = "Begin"
               /\ IF self # 1
                     THEN /\ pc' = [pc EXCEPT ![self] = "Help"]
                     ELSE /\ pc' = [pc EXCEPT ![self] = "Alone"]
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, idle, 
                               waiting, called, over, undone, begun, wanted, 
                               still, asks, times, degree, cur, rest, node, at, 
                               place, new, fresh, credit, had, stops >>

Alone(self) == /\ pc[self] = "Alone"
               /\ IF list # << >>
                     THEN /\ still' = TRUE
                          /\ pc' = [pc EXCEPT ![self] = "Stopped"]
                          /\ over' = over
                     ELSE /\ over' = TRUE
                          /\ pc' = [pc EXCEPT ![self] = "Done"]
                          /\ still' = still
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, idle, 
                               waiting, called, undone, begun, wanted, asks, 
                               times, degree, cur, rest, node, at, place, new, 
                               fresh, credit, had, stops >>

Stopped(self) == /\ pc[self] = "Stopped"
                 /\ ~wanted
                 /\ still' = FALSE
                 /\ pc' = [pc EXCEPT ![self] = "Choose"]
                 /\ UNCHANGED << graph, row, places, table, list, states, done, 
                                 given, busy, ending, joined, active, idle, 
                                 waiting, called, over, undone, begun, wanted, 
                                 asks, times, degree, cur, rest, node, at, 
                                 place, new, fresh, credit, had, stops >>

Choose(self) == /\ pc[self] = "Choose"
                /\ IF states + Cardinality(graph[row[Head(list)]]) > Most
                      THEN /\ table' = Fill([x \in 0 .. 2 * places - 1 |-> 0], InTable, row, 2 * places)
                           /\ places' = 2 * places
                           /\ pc' = [pc EXCEPT ![self] = "Choose"]
                           /\ UNCHANGED << list, given, busy, ending, joined, 
                                           active, idle, begun, cur, rest, 
                                           credit, had >>
                      ELSE /\ \/ /\ cur' = [cur EXCEPT ![self] = Head(list)]
                                 /\ list' = Tail(list)
                                 /\ rest' = [rest EXCEPT ![self] = graph[row[cur'[self]]]]
                                 /\ LET b == {x \in begun : x[1] = cur'[self]} IN
                                      /\ had' = [had EXCEPT ![self] = IF b = {} THEN 0 ELSE (CHOOSE x \in b : TRUE)[2]]
                                      /\ begun' = begun \ b
                                 /\ pc' = [pc EXCEPT ![self] = "One"]
                                 /\ UNCHANGED <<given, busy, ending, joined, active, idle, credit>>
                              \/ /\ begun = {}
                                 /\ busy' = TRUE
                                 /\ ending' = FALSE
                                 /\ joined' = 1
                                 /\ active' = 1
                                 /\ idle' = 0
                                 /\ given' = states
                                 /\ credit' = [credit EXCEPT ![self] = 0]
                                 /\ pc' = [pc EXCEPT ![self] = "Take"]
                                 /\ UNCHANGED <<list, begun, cur, rest, had>>
                           /\ UNCHANGED << places, table >>
                /\ UNCHANGED << graph, row, states, done, waiting, called, 
                                over, undone, wanted, still, asks, times, 
                                degree, node, at, place, new, fresh, stops >>

One(self) == /\ pc[self] = "One"
             /\ LET found == {n \in rest[self] : \A r \in InTable : row[r] # n} IN
                  LET l == CHOOSE l \in [1 .. Cardinality(found) -> found] : Range(l) = found IN
                    /\ row' = row \o l
                    /\ list' = list \o [i \in 1 .. Len(l) |-> Len(row') - Len(l) + i]
                    /\ table' = Fill(table, (Len(row') - Len(l) + 1) .. Len(row'), row', places)
                    /\ states' = states + Len(l)
                    /\ degree' = [degree EXCEPT ![row'[cur[self]]] = degree[row'[cur[self]]] + had[self] + Len(l)]
             /\ done' = done + 1
             /\ times' = [times EXCEPT ![row'[cur[self]]] = times[row'[cur[self]]] + 1]
             /\ rest' = [rest EXCEPT ![self] = {}]
             /\ cur' = [cur EXCEPT ![self] = 0]
             /\ pc' = [pc EXCEPT ![self] = "Alone"]
             /\ UNCHANGED << graph, places, given, busy, ending, joined, 
                             active, idle, waiting, called, over, undone, 
                             begun, wanted, still, asks, node, at, place, new, 
                             fresh, credit, had, stops >>

Collect(self) == /\ pc[self] = "Collect"
                 /\ Assert(waiting = {} /\ active = 0, 
                           "Failure of assertion at line 107, column 5.")
                 /\ LET all == Concat(undone, Worker) IN
                      list' = SelectSeq(all, LAMBDA r : \E x \in begun : x[1] = r) \o SelectSeq(all, LAMBDA r : \A x \in begun : x[1] # r) \o list
                 /\ undone' = [x \in Worker |-> << >>]
                 /\ busy' = FALSE
                 /\ pc' = [pc EXCEPT ![self] = "Check"]
                 /\ UNCHANGED << graph, row, places, table, states, done, 
                                 given, ending, joined, active, idle, waiting, 
                                 called, over, begun, wanted, still, asks, 
                                 times, degree, cur, rest, node, at, place, 
                                 new, fresh, credit, had, stops >>

Check(self) == /\ pc[self] = "Check"
               /\ Assert(Len(list) = states - done /\ Cardinality(InTable) = states /\ states <= Most, 
                         "Failure of assertion at line 110, column 5.")
               /\ pc' = [pc EXCEPT ![self] = "Alone"]
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, idle, 
                               waiting, called, over, undone, begun, wanted, 
                               still, asks, times, degree, cur, rest, node, at, 
                               place, new, fresh, credit, had, stops >>

Help(self) == /\ pc[self] = "Help"
              /\ self \in called \/ over
              /\ IF self \notin called
                    THEN /\ pc' = [pc EXCEPT ![self] = "Done"]
                         /\ UNCHANGED << called, credit >>
                    ELSE /\ called' = called \ {self}
                         /\ credit' = [credit EXCEPT ![self] = 0]
                         /\ pc' = [pc EXCEPT ![self] = "Take"]
              /\ UNCHANGED << graph, row, places, table, list, states, done, 
                              given, busy, ending, joined, active, idle, 
                              waiting, over, undone, begun, wanted, still, 
                              asks, times, degree, cur, rest, node, at, place, 
                              new, fresh, had, stops >>

Take(self) == /\ pc[self] = "Take"
              /\ states' = states + fresh[self]
              /\ credit' = [credit EXCEPT ![self] = credit[self] - fresh[self]]
              /\ fresh' = [fresh EXCEPT ![self] = 0]
              /\ pc' = [pc EXCEPT ![self] = "Loop"]
              /\ UNCHANGED << graph, row, places, table, list, done, given, 
                              busy, ending, joined, active, idle, waiting, 
                              called, over, undone, begun, wanted, still, asks, 
                              times, degree, cur, rest, node, at, place, new, 
                              had, stops >>

Loop(self) == /\ pc[self] = "Loop"
              /\ IF ending
                    THEN /\ list' = list \o new[self]
                         /\ new' = [new EXCEPT ![self] = << >>]
                         /\ pc' = [pc EXCEPT ![self] = "Leave"]
                         /\ UNCHANGED << ending, joined, active, idle, waiting, 
                                         called, cur >>
                    ELSE /\ IF list # << >>
                               THEN /\ \E keep \in IF idle = 0 THEN BOOLEAN ELSE {FALSE}:
                                         /\ LET all == IF keep THEN list ELSE list \o new[self] IN
                                              /\ cur' = [cur EXCEPT ![self] = Head(all)]
                                              /\ list' = Tail(all)
                                              /\ \E more \in IF joined < Cardinality(Worker) /\ idle = 0 /\ Len(all) > 1 THEN BOOLEAN ELSE {FALSE}:
                                                   IF more
                                                      THEN /\ joined' = joined + 1
                                                           /\ active' = active + 1
                                                           /\ called' = (called \cup {joined'})
                                                      ELSE /\ TRUE
                                                           /\ UNCHANGED << joined, 
                                                                           active, 
                                                                           called >>
                                         /\ IF ~keep
                                               THEN /\ IF idle > 0
                                                          THEN /\ \E s \in {x \in SUBSET waiting : Cardinality(x) = Min((Min(idle, Len(new[self]))), Cardinality(waiting))}:
                                                                    waiting' = waiting \ s
                                                          ELSE /\ TRUE
                                                               /\ UNCHANGED waiting
                                                    /\ new' = [new EXCEPT ![self] = << >>]
                                               ELSE /\ TRUE
                                                    /\ UNCHANGED << waiting, 
                                                                    new >>
                                    /\ pc' = [pc EXCEPT ![self] = "Room"]
                                    /\ UNCHANGED << ending, idle >>
                               ELSE /\ IF new[self] # << >>
                                          THEN /\ list' = new[self]
                                               /\ IF idle > 0
                                                     THEN /\ \E s \in {x \in SUBSET waiting : Cardinality(x) = Min((Min(idle, Len(new[self]))), Cardinality(waiting))}:
                                                               waiting' = waiting \ s
                                                     ELSE /\ TRUE
                                                          /\ UNCHANGED waiting
                                               /\ new' = [new EXCEPT ![self] = << >>]
                                               /\ pc' = [pc EXCEPT ![self] = "Loop"]
                                               /\ UNCHANGED << ending, idle >>
                                          ELSE /\ IF idle = active - 1
                                                     THEN /\ ending' = TRUE
                                                          /\ waiting' = {}
                                                          /\ pc' = [pc EXCEPT ![self] = "Leave"]
                                                          /\ idle' = idle
                                                     ELSE /\ idle' = idle + 1
                                                          /\ waiting' = (waiting \cup {self})
                                                          /\ pc' = [pc EXCEPT ![self] = "Sleep"]
                                                          /\ UNCHANGED ending
                                               /\ UNCHANGED << list, new >>
                                    /\ UNCHANGED << joined, active, called, 
                                                    cur >>
              /\ UNCHANGED << graph, row, places, table, states, done, given, 
                              busy, over, undone, begun, wanted, still, asks, 
                              times, degree, rest, node, at, place, fresh, 
                              credit, had, stops >>

Sleep(self) == /\ pc[self] = "Sleep"
               /\ self \notin waiting
               /\ idle' = idle - 1
               /\ pc' = [pc EXCEPT ![self] = "Loop"]
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, waiting, 
                               called, over, undone, begun, wanted, still, 
                               asks, times, degree, cur, rest, node, at, place, 
                               new, fresh, credit, had, stops >>

Room(self) == /\ pc[self] = "Room"
              /\ rest' = [rest EXCEPT ![self] = graph[row[cur[self]]]]
              /\ had' = [had EXCEPT ![self] = 0]
              /\ LET k == fresh[self] + Cardinality(graph[row[cur[self]]]) IN
                   IF ending
                      THEN /\ undone' = [undone EXCEPT ![self] = << cur[self] >>]
                           /\ pc' = [pc EXCEPT ![self] = "Take"]
                           /\ UNCHANGED << given, ending, waiting, credit >>
                      ELSE /\ IF k > credit[self]
                                 THEN /\ IF given + k - credit[self] > Most
                                            THEN /\ ending' = TRUE
                                                 /\ waiting' = {}
                                                 /\ undone' = [undone EXCEPT ![self] = << cur[self] >>]
                                                 /\ pc' = [pc EXCEPT ![self] = "Take"]
                                                 /\ UNCHANGED << given, credit >>
                                            ELSE /\ given' = given + k - credit[self]
                                                 /\ credit' = [credit EXCEPT ![self] = k]
                                                 /\ pc' = [pc EXCEPT ![self] = "Each"]
                                                 /\ UNCHANGED << ending, 
                                                                 waiting, 
                                                                 undone >>
                                 ELSE /\ pc' = [pc EXCEPT ![self] = "Each"]
                                      /\ UNCHANGED << given, ending, waiting, 
                                                      undone, credit >>
              /\ UNCHANGED << graph, row, places, table, list, states, done, 
                              busy, joined, active, idle, called, over, begun, 
                              wanted, still, asks, times, degree, cur, node, 
                              at, place, new, fresh, stops >>

Each(self) == /\ pc[self] = "Each"
              /\ IF rest[self] # {}
                    THEN /\ \E n \in rest[self]:
                              node' = [node EXCEPT ![self] = n]
                         /\ \/ /\ TRUE
                               /\ pc' = [pc EXCEPT ![self] = "Look"]
                               /\ UNCHANGED <<ending, waiting, undone, begun, asks>>
                            \/ /\ asks < Asks
                               /\ asks' = asks + 1
                               /\ ending' = TRUE
                               /\ waiting' = {}
                               /\ undone' = [undone EXCEPT ![self] = << cur[self] >>]
                               /\ begun' = (begun \cup {<< cur[self], had[self] >>})
                               /\ pc' = [pc EXCEPT ![self] = "Take"]
                         /\ UNCHANGED << done, times, degree, cur >>
                    ELSE /\ done' = done + 1
                         /\ times' = [times EXCEPT ![row[cur[self]]] = times[row[cur[self]]] + 1]
                         /\ degree' = [degree EXCEPT ![row[cur[self]]] = degree[row[cur[self]]] + had[self]]
                         /\ cur' = [cur EXCEPT ![self] = 0]
                         /\ pc' = [pc EXCEPT ![self] = "Take"]
                         /\ UNCHANGED << ending, waiting, undone, begun, asks, 
                                         node >>
              /\ UNCHANGED << graph, row, places, table, list, states, given, 
                              busy, joined, active, idle, called, over, wanted, 
                              still, rest, at, place, new, fresh, credit, had, 
                              stops >>

Look(self) == /\ pc[self] = "Look"
              /\ rest' = [rest EXCEPT ![self] = rest[self] \ {node[self]}]
              /\ at' = [at EXCEPT ![self] = Hash(node[self], places)]
              /\ IF place[self] = 0
                    THEN /\ row' = Append(row, node[self])
                         /\ place' = [place EXCEPT ![self] = Len(row')]
                    ELSE /\ row' = [row EXCEPT ![place[self]] = node[self]]
                         /\ place' = place
              /\ pc' = [pc EXCEPT ![self] = "Probe"]
              /\ UNCHANGED << graph, places, table, list, states, done, given, 
                              busy, ending, joined, active, idle, waiting, 
                              called, over, undone, begun, wanted, still, asks, 
                              times, degree, cur, node, new, fresh, credit, 
                              had, stops >>

Probe(self) == /\ pc[self] = "Probe"
               /\ IF table[at[self]] = 0
                     THEN /\ pc' = [pc EXCEPT ![self] = "Swap"]
                          /\ at' = at
                     ELSE /\ IF row[table[at[self]]] # node[self]
                                THEN /\ at' = [at EXCEPT ![self] = (at[self] + 1) % places]
                                     /\ pc' = [pc EXCEPT ![self] = "Probe"]
                                ELSE /\ pc' = [pc EXCEPT ![self] = "Each"]
                                     /\ at' = at
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, idle, 
                               waiting, called, over, undone, begun, wanted, 
                               still, asks, times, degree, cur, rest, node, 
                               place, new, fresh, credit, had, stops >>

Swap(self) == /\ pc[self] = "Swap"
              /\ IF table[at[self]] = 0
                    THEN /\ table' = [table EXCEPT ![at[self]] = place[self]]
                         /\ new' = [new EXCEPT ![self] = Append(new[self], place[self])]
                         /\ fresh' = [fresh EXCEPT ![self] = fresh[self] + 1]
                         /\ had' = [had EXCEPT ![self] = had[self] + 1]
                         /\ place' = [place EXCEPT ![self] = 0]
                         /\ pc' = [pc EXCEPT ![self] = "Each"]
                    ELSE /\ pc' = [pc EXCEPT ![self] = "Probe"]
                         /\ UNCHANGED << table, place, new, fresh, had >>
              /\ UNCHANGED << graph, row, places, list, states, done, given, 
                              busy, ending, joined, active, idle, waiting, 
                              called, over, undone, begun, wanted, still, asks, 
                              times, degree, cur, rest, node, at, credit, 
                              stops >>

Leave(self) == /\ pc[self] = "Leave"
               /\ active' = active - 1
               /\ IF active' = 0
                     THEN /\ waiting' = {}
                     ELSE /\ TRUE
                          /\ UNCHANGED waiting
               /\ IF self # 1
                     THEN /\ pc' = [pc EXCEPT ![self] = "Help"]
                     ELSE /\ pc' = [pc EXCEPT ![self] = "Last"]
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, idle, called, over, 
                               undone, begun, wanted, still, asks, times, 
                               degree, cur, rest, node, at, place, new, fresh, 
                               credit, had, stops >>

Last(self) == /\ pc[self] = "Last"
              /\ IF active = 0
                    THEN /\ pc' = [pc EXCEPT ![self] = "Collect"]
                         /\ UNCHANGED waiting
                    ELSE /\ waiting' = (waiting \cup {1})
                         /\ pc' = [pc EXCEPT ![self] = "Woken"]
              /\ UNCHANGED << graph, row, places, table, list, states, done, 
                              given, busy, ending, joined, active, idle, 
                              called, over, undone, begun, wanted, still, asks, 
                              times, degree, cur, rest, node, at, place, new, 
                              fresh, credit, had, stops >>

Woken(self) == /\ pc[self] = "Woken"
               /\ 1 \notin waiting
               /\ pc' = [pc EXCEPT ![self] = "Last"]
               /\ UNCHANGED << graph, row, places, table, list, states, done, 
                               given, busy, ending, joined, active, idle, 
                               waiting, called, over, undone, begun, wanted, 
                               still, asks, times, degree, cur, rest, node, at, 
                               place, new, fresh, credit, had, stops >>

w(self) == Begin(self) \/ Alone(self) \/ Stopped(self) \/ Choose(self)
              \/ One(self) \/ Collect(self) \/ Check(self) \/ Help(self)
              \/ Take(self) \/ Loop(self) \/ Sleep(self) \/ Room(self)
              \/ Each(self) \/ Look(self) \/ Probe(self) \/ Swap(self)
              \/ Leave(self) \/ Last(self) \/ Woken(self)

Main == /\ pc[0] = "Main"
        /\ IF stops < Stops
              THEN /\ stops' = stops + 1
                   /\ wanted' = TRUE
                   /\ IF busy /\ ~ending
                         THEN /\ ending' = TRUE
                              /\ waiting' = {}
                         ELSE /\ TRUE
                              /\ UNCHANGED << ending, waiting >>
                   /\ pc' = [pc EXCEPT ![0] = "Still"]
              ELSE /\ pc' = [pc EXCEPT ![0] = "Done"]
                   /\ UNCHANGED << ending, waiting, wanted, stops >>
        /\ UNCHANGED << graph, row, places, table, list, states, done, given, 
                        busy, joined, active, idle, called, over, undone, 
                        begun, still, asks, times, degree, cur, rest, node, at, 
                        place, new, fresh, credit, had >>

Still == /\ pc[0] = "Still"
         /\ still \/ over
         /\ Assert(LET known == {row[r] : r \in InTable}  open == {row[r] : r \in Range(list)} IN open \subseteq known /\ \A n \in known \ open : graph[n] \subseteq known, 
                   "Failure of assertion at line 194, column 5.")
         /\ wanted' = FALSE
         /\ pc' = [pc EXCEPT ![0] = "Main"]
         /\ UNCHANGED << graph, row, places, table, list, states, done, given, 
                         busy, ending, joined, active, idle, waiting, called, 
                         over, undone, begun, still, asks, times, degree, cur, 
                         rest, node, at, place, new, fresh, credit, had, stops >>

main == Main \/ Still

(* Allow infinite stuttering to prevent deadlock on termination. *)
Terminating == /\ \A self \in ProcSet: pc[self] = "Done"
               /\ UNCHANGED vars

Next == main
           \/ (\E self \in Worker: w(self))
           \/ Terminating

Spec == Init /\ [][Next]_vars

Termination == <>(\A self \in ProcSet: pc[self] = "Done")

\* END TRANSLATION 
=============================================================================
