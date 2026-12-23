(* Tests of effects: handlers inside of handlers, effects that go to an outer handler, exceptions through fibers,
   continuations that are used twice or never, shallow handlers, and a scheduler with many fibers. *)

open Effect

type _ Effect.t += Ask : string -> int Effect.t | Yield : unit Effect.t | Fork : (unit -> unit) -> unit Effect.t | Nobody : int -> unit Effect.t

let p = Printf.printf

(* A handler that answers. *)
let answer f =
  Deep.match_with f ()
    {
      retc = (fun x -> p "returned %d\n" x; x + 1);
      exnc = (fun e -> p "raised %s\n" (Printexc.to_string e); -1);
      effc = (fun (type a) (e : a t) -> match e with Ask s -> Some (fun (k : (a, _) Deep.continuation) -> p "asked %s\n" s; let r = Deep.continue k (String.length s) in p "after %s: %d\n" s r; r * 2) | _ -> None);
    }

let simple () =
  p "%d\n" (answer (fun () -> perform (Ask "one") + perform (Ask "three")));
  p "%d\n" (answer (fun () -> 5));
  p "%d\n" (answer (fun () -> ignore (perform (Ask "x")); failwith "inside"))

(* The inner handler does not know the effect. *)
let nested () =
  let r =
    answer (fun () ->
        let a =
          Deep.try_with
            (fun () -> let a = perform (Ask "outer") in perform Yield; a + perform (Ask "again"))
            ()
            { effc = (fun (type a) (e : a t) -> match e with Yield -> Some (fun (k : (a, _) Deep.continuation) -> p "yield\n"; Deep.continue k ()) | _ -> None) }
        in
        a * 10)
  in
  p "%d\n" r

let unhandled () =
  (try perform (Nobody 1) with Unhandled (Nobody n) -> p "nobody handles %d\n" n);
  (try ignore (answer (fun () -> (try perform (Nobody 2) with Unhandled (Nobody n) -> p "not here either: %d\n" n); perform (Ask "ok"))) with e -> p "%s\n" (Printexc.to_string e));
  (try ignore (answer (fun () -> perform (Nobody 3); 1)) with e -> p "%s\n" (Printexc.to_string e));
  p "%s\n" (Printexc.to_string (Unhandled (Nobody 4)))

let twice () =
  let saved = ref None in
  let r =
    Deep.match_with
      (fun () -> perform Yield; 7)
      ()
      { retc = Fun.id; exnc = raise; effc = (fun (type a) (e : a t) -> match e with Yield -> Some (fun (k : (a, _) Deep.continuation) -> saved := Some (fun () -> Deep.continue k ()); 0) | _ -> None) }
  in
  p "first %d\n" r;
  (match !saved with
  | Some f ->
      p "later %d\n" (f ());
      (try p "%d\n" (f ()) with Continuation_already_resumed -> p "already resumed\n")
  | None -> ())

let discontinued () =
  let r =
    Deep.match_with
      (fun () -> try perform Yield; "went on" with Exit -> "stopped" | e -> Printexc.to_string e)
      ()
      { retc = Fun.id; exnc = Printexc.to_string; effc = (fun (type a) (e : a t) -> match e with Yield -> Some (fun (k : (a, _) Deep.continuation) -> Deep.discontinue k Exit) | _ -> None) }
  in
  p "%s\n" r;
  let r =
    Deep.match_with
      (fun () -> Fun.protect ~finally:(fun () -> p "finally\n") (fun () -> perform Yield); "went on")
      ()
      { retc = Fun.id; exnc = Printexc.to_string; effc = (fun (type a) (e : a t) -> match e with Yield -> Some (fun (k : (a, _) Deep.continuation) -> Deep.discontinue k Not_found) | _ -> None) }
  in
  p "%s\n" r

(* A scheduler: the fibers take turns. They allocate, so that the collector sees their stacks. *)
let scheduler n rounds =
  let queue = Queue.create () in
  let next () = if not (Queue.is_empty queue) then (Queue.pop queue) () in
  let trace = Buffer.create 100 in
  let rec spawn f =
    Deep.match_with f ()
      {
        retc = (fun () -> next ());
        exnc = (fun e -> Buffer.add_string trace (Printexc.to_string e); next ());
        effc =
          (fun (type a) (e : a t) ->
            match e with
            | Yield -> Some (fun (k : (a, _) Deep.continuation) -> Queue.push (fun () -> Deep.continue k ()) queue; next ())
            | Fork f -> Some (fun (k : (a, _) Deep.continuation) -> Queue.push (fun () -> Deep.continue k ()) queue; spawn f)
            | _ -> None);
      }
  in
  let sum = ref 0 in
  let rec work i r l = if r = 0 then sum := !sum + List.fold_left ( + ) 0 l else begin
    if i < 5 && r > rounds - 2 then Buffer.add_string trace (Printf.sprintf "%d.%d " i r);
    let l = List.map (fun x -> x + i) (r :: l) in
    perform Yield;
    work i (r - 1) l
  end in
  spawn (fun () ->
      for i = 1 to n do perform (Fork (fun () -> work i rounds [])) done;
      if n > 3 then failwith "end of the first");
  p "%s\n%d\n" (Buffer.contents trace) !sum

(* A generator out of an iteration. *)
let generate iter =
  let rec next = ref (fun () ->
    Deep.match_with
      (fun () -> iter (fun x -> perform (Ask x) |> ignore); None)
      ()
      { retc = Fun.id; exnc = raise; effc = (fun (type a) (e : a t) -> match e with Ask x -> Some (fun (k : (a, _) Deep.continuation) -> next := (fun () -> Deep.continue k 0); Some x) | _ -> None) })
  in
  fun () -> !next ()

let generators () =
  let a = generate (fun f -> List.iter f [ "a"; "b"; "c" ]) and b = generate (fun f -> Hashtbl.iter (fun k _ -> f k) (let h = Hashtbl.create 3 in List.iter (fun x -> Hashtbl.add h x ()) [ "x"; "y"; "z"; "u" ]; h)) in
  let rec both () = match a (), b () with
    | None, None -> p "\n"
    | x, y -> let s = Option.value ~default:"-" in p "%s%s " (s x) (s y); if x <> None && y <> None then both () else p "\n" in
  both ()

let shallow () =
  let rec run : type a. (a, unit) Shallow.continuation -> a -> int -> unit = fun k x n ->
    Shallow.continue_with k x
      { retc = (fun () -> p "done after %d\n" n); exnc = (fun e -> p "exception %s after %d\n" (Printexc.to_string e) n);
        effc = (fun (type b) (e : b t) -> match e with
          | Ask s -> Some (fun (k : (b, _) Shallow.continuation) -> p "%s " s; run k (n + 1) (n + 1))
          | Yield -> Some (fun (k : (b, _) Shallow.continuation) -> if n > 4 then Shallow.discontinue_with k Exit { retc = (fun () -> p "end\n"); exnc = (fun e -> p "stopped by %s\n" (Printexc.to_string e)); effc = (fun _ -> None) } else run k () n)
          | _ -> None) }
  in
  run (Shallow.fiber (fun () -> for i = 1 to 3 do p "[%d] " (perform (Ask "s")) done)) () 0;
  run (Shallow.fiber (fun () -> while true do p "(%d) " (perform (Ask "t")); perform Yield done)) () 0

(* Deep calls inside of a fiber. *)
let deep () =
  let rec depth n = if n = 0 then perform (Ask "bottom") else 1 + depth (n - 1) in
  p "%d\n" (answer (fun () -> depth 20000))

let () =
  simple (); nested (); unhandled (); twice (); discontinued ();
  scheduler 3 4; scheduler 40 30; scheduler 200 5;
  generators (); shallow (); deep ();
  for i = 1 to 3 do scheduler 20 (10 * i) done

(* Fibers whose functions call themselves deeply, with an effect at the bottom, and collections meanwhile. The depth can be
   given, since a collection at every allocation takes long with a deep stack. *)
let depth = if Array.length Sys.argv > 1 then int_of_string Sys.argv.(1) else 3_000_000

type _ Effect.t += Bottom : int -> int Effect.t

let rec down n = if n = 0 then perform (Bottom 7) else 1 + down (n - 1)
let rec build n = if n = 0 then [] else let l = build (n - 1) in n :: l

let () =
  let deep f =
    Deep.match_with f ()
      { retc = (fun x -> x); exnc = raise; effc = (fun (type a) (e : a Effect.t) -> match e with Bottom k -> Some (fun (c : (a, _) Deep.continuation) -> Deep.continue c (k * 6)) | _ -> None) }
  in
  Printf.printf "deep fiber: %d\n" (deep (fun () -> down depth));
  Printf.printf "two deep fibers: %d\n" (deep (fun () -> down (depth / 3) + deep (fun () -> down (depth / 3) + List.length (build (depth / 6)))));
  Printf.printf "list built in a fiber: %d\n" (deep (fun () -> List.fold_left ( + ) 0 (build (depth / 3))))
