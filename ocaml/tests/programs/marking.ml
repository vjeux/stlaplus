(* marking [SEED [STEPS]]: moves references from one place to another, in all ways in which a program can write, while the collector
   marks in slices. Often it is the only reference to an object, and it goes from a place where the collector has not been to one where it
   has. What the objects are is written down beside them in bytes, which refer to nothing, and compared again and again. What weak
   pointers still have depends on the collector, so nothing that is printed depends on it.

   For the port: STLA_OCAML=stress=1,always=1,slice=1,check=1, also with log=2 and list=3, or least=300 in place of stress=1. *)

type node = Leaf | Node of { size : int; mutable v : value }
and cell = { id : int; text : string; mutable x : value; mutable y : value }
and value = Nothing | Cell of cell

let argument i d = if Array.length Sys.argv > i then int_of_string Sys.argv.(i) else d
let seed = ref (argument 1 1)
let steps = argument 2 4000

let rnd n =
  seed := ((!seed * 1103515245) + 12345) land 0x3fffffff;
  (!seed lsr 8) mod n

(* Numbers for what depends on the collector: they must not change what the rest does. *)
let seed2 = ref 77

let rnd2 n =
  seed2 := ((!seed2 * 1103515245) + 12345) land 0x3fffffff;
  (!seed2 lsr 8) mod n

(* A table of numbers in bytes. *)
let numbers n = Bytes.make (4 * n) '\000'
let number t i = Bytes.get_uint16_le t (4 * i) lor (Bytes.get_uint16_le t ((4 * i) + 2) lsl 16)

let set_number t i n =
  Bytes.set_uint16_le t (4 * i) (n land 0xffff);
  Bytes.set_uint16_le t ((4 * i) + 2) (n lsr 16)

let most = 200_000
let first = numbers most
let second = numbers most
let count = ref 0

(* For objects that depend on the collector. *)
let count2 = ref (most / 2)
let number_of = function Nothing -> 0 | Cell c -> c.id
let text id = String.make (1 + (id mod 40)) (Char.chr (65 + (id mod 26)))

let cell_with count x y =
  incr count;
  let id = !count in
  set_number first id (number_of x);
  set_number second id (number_of y);
  Cell { id; text = text id; x; y }

let cell x y = cell_with count x y
let set_x c v = set_number first c.id (number_of v); c.x <- v
let set_y c v = set_number second c.id (number_of v); c.y <- v

exception Wrong of string

let rec check what depth v id =
  match v with
  | Nothing -> if id <> 0 then raise (Wrong (Printf.sprintf "%s: %d is not there" what id))
  | Cell c ->
      if c.id <> id then raise (Wrong (Printf.sprintf "%s: %d in place of %d" what c.id id));
      let n = String.length c.text in
      if n <> 1 + (id mod 40) || c.text.[0] <> Char.chr (65 + (id mod 26)) || c.text.[n - 1] <> c.text.[0] then raise (Wrong (Printf.sprintf "%s: the text of %d" what id));
      if depth > 0 then begin
        check what (depth - 1) c.x (number first id);
        check what (depth - 1) c.y (number second id)
      end

(* Garbage of all sizes. *)
let sink = ref (Obj.repr 0)

let churn_with rnd n =
  for i = 1 to n do
    match rnd 9 with
    | 0 -> sink := Obj.repr [ i; i + 1 ]
    | 1 -> sink := Obj.repr (Bytes.create (rnd 100))
    | 2 -> sink := Obj.repr (Array.make (1 + rnd 20) i)
    | 3 -> sink := Obj.repr (float_of_int i)
    | 4 -> sink := Obj.repr (fun () -> i + n)
    | 5 -> sink := Obj.repr (ref !sink); sink := Obj.repr i
    | 6 -> if rnd 20 = 0 then sink := Obj.repr (Array.make (257 + rnd 3000) !sink); sink := Obj.repr 0
    | _ -> ignore (Sys.opaque_identity (i, n))
  done

let churn n = churn_with rnd n

(* Places that have one value. *)
type place = { name : string; get : unit -> value; set : value -> unit }

class holder = object
  val mutable v = Nothing
  method get = v
  method set w = v <- w
end

module M = Map.Make (Int)

exception Carry of value

type _ Effect.t += Wait : value option Effect.t

(* The value is a local variable of a fiber that waits. *)
let fiber () =
  let said = ref Nothing in
  let waiting : (value option, unit) Effect.Deep.continuation option ref = ref None in
  let rec hold v =
    match Effect.perform Wait with
    | None -> said := v; hold v
    | Some w -> hold w
  in
  let effc (type a) (e : a Effect.t) : ((a, unit) Effect.Deep.continuation -> unit) option =
    match e with Wait -> Some (fun k -> waiting := Some k) | _ -> None
  in
  Effect.Deep.match_with hold Nothing { retc = Fun.id; exnc = raise; effc };
  let go x =
    match !waiting with
    | Some k -> waiting := None; Effect.Deep.continue k x
    | None -> raise (Wrong "a fiber")
  in
  (fun () -> go None; let v = !said in said := Nothing; v), fun v -> go (Some v)

let there = function Some v -> v | None -> raise (Wrong "an ephemeron without its data")

let signals = ref [ Sys.sigint; Sys.sigterm; Sys.sighup; Sys.sigusr1; Sys.sigusr2; Sys.sigalrm ]

let kinds : (string * (unit -> (unit -> value) * (value -> unit))) list = [
  "field", (fun () -> let r = { id = 0; text = ""; x = Nothing; y = Nothing } in (fun () -> r.x), fun v -> r.x <- v);
  "last field", (fun () -> let r = { id = 0; text = ""; x = Nothing; y = Nothing } in (fun () -> r.y), fun v -> r.y <- v);
  "ref", (fun () -> let r = ref Nothing in (fun () -> !r), fun v -> r := v);
  "ref in a list", (fun () -> let l = List.init 5 (fun _ -> ref Nothing) in (fun () -> !(List.nth l 3)), fun v -> List.nth l 3 := v);
  "array", (fun () -> let a = Array.make 9 Nothing and i = rnd 9 in (fun () -> a.(i)), fun v -> a.(i) <- v);
  "long array", (fun () -> let a = Array.make 700 Nothing and i = rnd 700 in (fun () -> a.(i)), fun v -> a.(i) <- v);
  "very long array", (fun () -> let a = Array.make 6000 Nothing and i = rnd 6000 in (fun () -> a.(i)), fun v -> a.(i) <- v);
  "blit", (fun () -> let a = Array.make 12 Nothing and i = rnd 10 in
    (fun () -> a.(i)), fun v -> let b = [| Nothing; v; Nothing |] in churn (rnd 3); Array.blit b 1 a i 1);
  "blit of an array to itself", (fun () -> let a = Array.make 40 Nothing and at = ref 0 in
    (fun () ->
      let k = 1 + rnd 9 in
      if !at + k < 30 then (Array.blit a !at a (!at + k) 5; Array.fill a !at k Nothing; at := !at + k)
      else (Array.blit a !at a 0 5; if !at >= 5 then Array.fill a !at 5 Nothing; at := 0);
      a.(!at)), fun v -> a.(!at) <- v);
  "fill", (fun () -> let a = Array.make 30 Nothing and i = rnd 20 in (fun () -> a.(i + rnd 5)), fun v -> Array.fill a i 5 v);
  "atomic", (fun () -> let a = Atomic.make Nothing in (fun () -> Atomic.get a), fun v -> ignore (Atomic.exchange a v));
  "atomic set", (fun () -> let a = Atomic.make Nothing in (fun () -> Atomic.get a), fun v -> Atomic.set a v);
  "compare and set", (fun () -> let a = Atomic.make Nothing in
    (fun () -> Atomic.get a), fun v -> if not (Atomic.compare_and_set a (Atomic.get a) v) then raise (Wrong "compare and set"));
  "table", (fun () -> let h = Hashtbl.create 3 in for i = 1 to 20 do Hashtbl.replace h i Nothing done; let k = 1 + rnd 20 in
    (fun () -> Hashtbl.find h k), fun v -> Hashtbl.replace h k v);
  "table with other sizes", (fun () -> let h = Hashtbl.create 3 in Hashtbl.add h 0 Nothing;
    (fun () -> Hashtbl.find h 0), fun v -> Hashtbl.remove h 0; if Hashtbl.length h > 50 then Hashtbl.reset h else Hashtbl.add h (1 + rnd 1000) Nothing; Hashtbl.add h 0 v);
  "object", (fun () -> let o = new holder in (fun () -> o#get), fun v -> o#set v);
  "lazy value", (fun () -> let l = ref (lazy Nothing) in (fun () -> Lazy.force !l), fun v -> l := lazy (churn 2; v));
  "map", (fun () -> let m = ref M.empty and k = rnd 30 in for i = 0 to 29 do m := M.add i Nothing !m done; (fun () -> M.find k !m), fun v -> m := M.add k v !m);
  "queue", (fun () -> let q = Queue.create () in Queue.add Nothing q; (fun () -> let v = Queue.pop q in churn 1; Queue.add v q; v), fun v -> Queue.clear q; Queue.add v q);
  "stack", (fun () -> let s = Stack.create () in Stack.push Nothing s; (fun () -> Stack.top s), fun v -> ignore (Stack.pop s); Stack.push v s);
  "exception", (fun () -> let e = ref (Carry Nothing) in (fun () -> try raise !e with Carry v -> v), fun v -> e := Carry v);
  "function", (fun () -> let f = ref (fun () -> Nothing) in (fun () -> !f ()), fun v -> f := fun () -> v);
  "partial application", (fun () -> let f = ref (fun _ -> Nothing) and g a b _ = if b > 0 then a else Nothing in (fun () -> !f ()), fun v -> f := Sys.opaque_identity g v (1 + rnd 3));
  "recursive value", (fun () -> let r = ref Nothing in
    (fun () -> !r), fun v -> let rec a = v :: b and b = Nothing :: a in churn 1; r := List.hd (List.tl (List.tl a)));
  "ephemeron", (fun () -> let key = ref (ref 0) in let e = ref (Ephemeron.K1.make !key Nothing) in
    (fun () -> there (Ephemeron.K1.query !e !key)), fun v -> if rnd 2 = 0 then key := ref 1; e := Ephemeron.K1.make !key v);
  "data of an ephemeron", (fun () -> let key = ref 0 and e = ref (Obj.Ephemeron.create 1) in
    Obj.Ephemeron.set_key !e 0 (Obj.repr key); Obj.Ephemeron.set_data !e (Obj.repr Nothing);
    (fun () -> if there (Obj.Ephemeron.get_key !e 0) != Obj.repr key then raise (Wrong "a key"); Obj.obj (there (Obj.Ephemeron.get_data !e))),
    fun v ->
      Obj.Ephemeron.set_data !e (Obj.repr v);
      if rnd 3 = 0 then begin
        let f = Obj.Ephemeron.create 2 in
        Obj.Ephemeron.blit_key !e 0 f 1 1; churn 1; Obj.Ephemeron.blit_data !e f;
        let g = Obj.Ephemeron.create 1 in
        Obj.Ephemeron.blit_key f 1 g 0 1; churn 1; Obj.Ephemeron.blit_data f g; e := g
      end);
  "fiber", fiber;
  "field of a constructor", (fun () -> let n = Node { size = 1; v = Nothing } in
    (fun () -> match n with Node r -> r.v | Leaf -> Nothing), fun v -> match n with Node r -> r.v <- v | Leaf -> ());
  "Obj.set_field", (fun () -> let r = Obj.repr (ref Nothing) in (fun () -> Obj.obj (Obj.field r 0)), fun v -> Obj.set_field r 0 (Obj.repr v));
  "dynamic array", (fun () -> let d = Dynarray.create () in for _ = 1 to 6 do Dynarray.add_last d Nothing done;
    (fun () -> Dynarray.get d 3), fun v -> Dynarray.set d 3 v; if rnd 2 = 0 then Dynarray.add_last d Nothing else if Dynarray.length d > 4 then Dynarray.remove_last d);
  "value of the domain", (fun () -> let k = Domain.DLS.new_key (fun () -> Nothing) in (fun () -> Domain.DLS.get k), fun v -> Domain.DLS.set k v);
  "function for a signal", (fun () -> let s = List.hd !signals in signals := List.tl !signals;
    let out = ref Nothing in
    let put v = ignore (Sys.signal s (Signal_handle (fun _ -> out := v))) in
    put Nothing;
    (fun () -> match Sys.signal s Signal_default with
      | Signal_handle f as h -> ignore (Sys.signal s h); f 0; let v = !out in out := Nothing; v
      | _ -> raise (Wrong "a signal")), put);
]

let make_places () =
  let l = ref [] in
  for _ = 1 to 3 do List.iter (fun (name, make) -> let get, set = make () in l := { name; get; set } :: !l) kinds done;
  Array.of_list (List.rev !l)

(* The second half of the places is behind a long chain, so the collector comes there late. *)
type chain = End of place array | Link of chain * string

let early = make_places ()
let half = Array.length early
let chain = let c = ref (End (make_places ())) in for i = 1 to 700 do c := Link (!c, String.make (1 + (i mod 9)) 'x') done; !c
let rec behind = function End a -> a | Link (c, _) -> behind c
let place i = if i < half then early.(i) else (behind chain).(i - half)
let all = 2 * half
let each f = for i = 0 to all - 1 do f i (place i) done
let wanted = numbers all
let put i v = set_number wanted i (number_of v); (place i).set v

let take i =
  let p = place i in
  let v = p.get () in
  if number_of v <> number wanted i then raise (Wrong (Printf.sprintf "%s: %d in place of %d" p.name (number_of v) (number wanted i)));
  v

(* Weak pointers, and what was found with them: what is there has to be whole. *)
let weak = Array.init 6 (fun _ -> Weak.create 10)
let weak_ids = numbers 60
let found = Array.make 20 Nothing
let found_ids = numbers 20

let keep v = let k = rnd2 20 in found.(k) <- v; set_number found_ids k (number_of v)

let look_at_weak () =
  let a = rnd2 6 and i = rnd2 10 in
  let id = number weak_ids ((10 * a) + i) in
  (match rnd2 3 with
  | 0 -> (match Weak.get weak.(a) i with
      | Some c -> churn_with rnd2 2; check "a weak pointer" 3 (Cell c) id; keep (Cell c)
      | None -> churn_with rnd2 2)
  | 1 -> (match Weak.get_copy weak.(a) i with
      (* The copy has the number of the other one, so only what is in it is kept. *)
      | Some c -> churn_with rnd2 2; check "the copy of a weak pointer" 3 (Cell c) id; keep c.x
      | None -> churn_with rnd2 2)
  | _ ->
      let b = rnd2 6 and j = rnd2 5 and i = min i 5 in
      Weak.blit weak.(a) i weak.(b) j 5;
      let l = List.init 5 (fun k -> number weak_ids ((10 * a) + i + k)) in
      List.iteri (fun k id -> set_number weak_ids ((10 * b) + j + k) id) l);
  let k = rnd2 20 in
  check "something found" 3 found.(k) (number found_ids k);
  if rnd2 4 = 0 then keep Nothing

(* Objects that after a while only weak pointers know. *)
let short = Array.make 60 Nothing
let short_weak = Weak.create 60
let short_ids = numbers 60

let step_with_short () =
  let k = rnd2 60 in
  let cell = cell_with count2 in
  match rnd2 5 with
  | 0 | 1 ->
      let c = match cell (cell (cell Nothing Nothing) Nothing) (cell Nothing Nothing) with Cell c -> c | Nothing -> assert false in
      short.(k) <- Cell c; Weak.set short_weak k (Some c); set_number short_ids k c.id
  | 2 -> short.(k) <- Nothing
  | 3 -> (match Weak.get_copy short_weak k with Some c -> check "a copy" 4 (Cell c) (number short_ids k); keep c.x; keep c.y | None -> ())
  | _ -> (match Weak.get short_weak k with Some c -> check "a weak pointer" 4 (Cell c) (number short_ids k); keep (Cell c) | None -> ())

(* A recursive value with numbers in it, which are not references. The blocks for such values are there before the numbers are, so the
   collector can have noted that it still has to look at one, and then finds the numbers there. *)
let rec_with_numbers () =
  let n = float_of_int (rnd 1000) in
  let long = if rnd 3 = 0 then 200 + rnd 800 else 4 in
  let rec a = [| (churn long; n +. 0.5); n; 1e300 |] and f = fun () -> a.(0) +. b.(1) and b = [| n; (churn long; n *. 2.) |] in
  churn 3;
  if f () <> n +. 0.5 +. (n *. 2.) || a.(1) <> n then raise (Wrong "numbers")

(* More weak pointers in old objects get new values at once than a small log has room for. Only the list is a local variable, so its
   elements move. *)
let old_weak = Array.init 12 (fun _ -> Weak.create 1)
let many_weak () =
  let l = List.init (Array.length old_weak) (fun i -> ref (1000000 + i)) in
  List.iteri (fun i x -> Weak.set old_weak.(i) 0 (Some x)) l;
  churn (100 + rnd 300);
  List.iteri (fun i x -> match Weak.get old_weak.(i) 0 with Some y when y == x && !y = 1000000 + i -> () | _ -> raise (Wrong "many weak pointers")) l

(* A long list that makes the marking long. Its middle moves to its end and back. *)
let ballast =
  let l = ref Nothing in
  for _ = 1 to 1500 do l := cell !l Nothing done;
  !l

let rec down v n = match v with Cell c when n > 0 && c.x <> Nothing -> down c.x (n - 1) | v -> v

let step () =
  let n = all in
  (* Often from a place where the collector comes late to one where it was already. *)
  let i = if rnd 2 = 0 then half + rnd half else rnd n in
  let j = if rnd 2 = 0 then rnd half else rnd n in
  match rnd 16 with
  | 0 | 1 | 2 | 3 ->
      (* The only reference goes to another place, sometimes after a while. *)
      let v = take i in
      put i Nothing; churn (rnd 4); if i <> j then put j v else put i v
  | 4 -> let v = take i and w = take j in put i w; churn (rnd 3); put j v; if i = j then put i v
  | 5 | 6 -> let v = take i in let w = take j in put (rnd n) (cell v w)
  | 7 -> put i Nothing
  | 8 | 9 -> (
      (* The same with a field of an object. *)
      match take i, take j with
      | Cell c, Cell d ->
          let v = if rnd 2 = 0 then (let v = c.x in set_x c Nothing; v) else (let v = c.y in set_y c Nothing; v) in
          churn (rnd 4);
          if rnd 2 = 0 then set_x d v else set_y d v
      | _ -> put i (cell Nothing Nothing))
  | 10 -> (match take i with Cell c -> let v = c.x in set_x c c.y; churn (rnd 3); set_y c v | Nothing -> put i (cell (take j) Nothing))
  | 11 -> (match take i with Cell c -> put j (cell c.x c.y) | Nothing -> ())
  | 12 -> check (place i).name 6 (take i) (number wanted i)
  | 13 -> (
      match take i with
      | Cell c -> let a = rnd 6 and k = rnd 10 in Weak.set weak.(a) k (Some c); set_number weak_ids ((10 * a) + k) c.id
      | Nothing -> ())
  | 14 -> look_at_weak ()
  | _ -> (
      if rnd 20 = 0 then rec_with_numbers ();
      if rnd 30 = 0 then many_weak ();
      if rnd 40 = 0 then (
        match take i with
        | Cell c when c.x == Nothing || c.y == Nothing ->
            let c = match cell c.x c.y with Cell c -> c | Nothing -> assert false in
            Gc.finalise (fun c -> check "something lost" 3 (Cell c) c.id; churn_with rnd2 1; keep (Cell c)) c
        | _ -> ());
      if rnd 100 = 0 then (let v : value = Marshal.from_string (Marshal.to_string (take i) []) 0 in check "a copy" 6 v (number wanted i));
      (* From somewhere in the list to a place, and back. *)
      match down ballast (rnd 1400) with
      | Cell c -> let v = c.x in let id = number_of v in c.x <- Nothing; put i v; churn (rnd 5); let v = take i in put i Nothing; c.x <- v; if number_of v <> id then raise (Wrong "the list")
      | Nothing -> ())

let () =
  try
    for s = 1 to steps do
      step ();
      step_with_short ();
      if s mod 500 = 0 then begin
        each (fun i p -> check p.name 5 (take i) (number wanted i));
        check "the list" 1600 ballast 1500;
        Array.iteri (fun k v -> check "something found" 3 v (number found_ids k)) found;
        let sum = ref 0 in
        each (fun i _ -> sum := ((!sum * 31) + number wanted i) land 0xffffff);
        Printf.printf "%d: %d objects, %d\n%!" s !count !sum
      end
    done;
    Gc.full_major ();
    each (fun i p -> check p.name 5 (take i) (number wanted i));
    print_endline "all right"
  with Wrong s -> Printf.printf "wrong: %s\n" s; exit 1
