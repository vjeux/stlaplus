(* Puts the translated units together: which functions are needed, the files, and the tables for the whole program. *)

open Ir
open Lower

type unit_out = {
  src : Load.source;
  mutable entries : entry list;
  mutable start : fn list;  (** what runs when the program starts, in order *)
  mutable start_name : string;
  mutable program : string list;  (** the programs that contain it *)
}

let all : unit_out list ref = ref []  (* in the order in which they start *)

(** The functions of a unit, inner ones first. *)
let functions u = List.concat_map (fun (e : entry) -> e.fns @ match e.item with Function f -> [ f ] | _ -> []) u.entries

(** Code that runs at the start becomes functions as well. *)
let start_functions u =
  let st = Emit.no_fn in
  let taken = Hashtbl.create 100 in
  List.iter (fun f -> Hashtbl.replace taken f.fname ()) (functions u);
  let make name at body =
    let rec free n = if Hashtbl.mem taken n then free (n ^ "_") else n in
    let name = free name in
    Hashtbl.replace taken name ();
    let f = { st with fid = fresh (); fname = name; fmod = Emit.module_part name; body; floc = at } in
    u.start <- f :: u.start;
    f
  in
  u.entries <-
    List.map
      (fun (e : entry) ->
        match e.item with
        | Global (g, x) -> { e with item = Global (g, x); fns = e.fns @ [ make (g.gname ^ "_init") e.at (mk ~loc:x.loc U (SetGlob (g, x))) ] }
        | Effect (n, x) -> { e with fns = e.fns @ [ make (Emit.module_part n ^ "." ^ Emit.last_part n) e.at x ]; item = Effect (n, x) }
        | Exn d -> { e with fns = e.fns @ [ make (d.xname ^ "_init") e.at (Prims.app (Prims.op ~eff:Prims.writes "define" (Printf.sprintf "vm.define(%s)" d.xname) [] U) []) ] }
        | _ -> e)
      u.entries;
  u.start <- List.rev u.start

(** Marks what the programs use, and gives the units that each of them starts: like OCaml's linker, those that a unit of the
    program refers to, those that these refer to, and so on. Libraries are written only as far as they are needed. *)
let reach programs =
  let globs : (string, fn) Hashtbl.t = Hashtbl.create 1000 in
  let exns : (string, fn) Hashtbl.t = Hashtbl.create 100 in
  let unit_of : (int, unit_out) Hashtbl.t = Hashtbl.create 10000 in
  List.iter
    (fun u ->
      List.iter (fun f -> f.live <- false; f.valued <- false; Hashtbl.replace unit_of f.fid u) (functions u @ u.start);
      List.iter
        (fun (e : entry) ->
          match e.item, List.rev e.fns with
          | Global (g, _), f :: _ -> Hashtbl.replace globs (u.src.Load.space ^ "\n" ^ g.gname) f
          | Exn d, f :: _ -> Hashtbl.replace exns (d.xunit ^ "." ^ d.xname) f
          | _ -> ())
        u.entries)
    !all;
  let of_program p =
    let todo = Queue.create () in
    let seen = Hashtbl.create 10000 and touched = Hashtbl.create 100 in
    let need f =
      if not (Hashtbl.mem seen f.fid) then begin
        Hashtbl.replace seen f.fid ();
        f.live <- true;
        Queue.add f todo
      end
    in
    let rec touch u =
      if not (Hashtbl.mem touched u.src.Load.uname) then begin
        Hashtbl.replace touched u.src.Load.uname ();
        List.iter (fun n -> Option.iter touch (List.find_opt (fun u -> u.src.Load.uname = n) !all)) (Hashtbl.find_all Lower.refers u.src.Load.uname);
        if u.src.Load.library then
          List.iter
            (fun (e : entry) ->
              match e.item, List.rev e.fns with
              | Global (_, x), f :: _ -> if not (Analyze.droppable x) then need f
              | Effect _, f :: _ -> need f
              | _ -> ())
            u.entries
        else List.iter need u.start
      end
    in
    List.iter (fun u -> if (not u.src.Load.library) && u.src.Load.space = p then (touch u; List.iter need (functions u))) !all;
    while not (Queue.is_empty todo) do
      let f = Queue.pop todo in
      (match Hashtbl.find_opt unit_of f.fid with
      | Some u when not (Hashtbl.mem touched u.src.Load.uname) -> failwith (Printf.sprintf "%s: %s is used, but its unit does not start" p f.fname)
      | _ -> ());
      Analyze.iter_exp
        (fun e ->
          match e.d with
          | Call (g, _) -> need g
          | FnVal g -> g.valued <- true; need g
          | Const (Cexn d) -> Option.iter need (Hashtbl.find_opt exns (d.xunit ^ "." ^ d.xname))
          | Glob g -> Option.iter need (Hashtbl.find_opt globs (g.gunit ^ "\n" ^ g.gname))
          | _ -> ())
        f.body
    done;
    p, List.filter (fun u -> Hashtbl.mem touched u.src.Load.uname) !all
  in
  List.map of_program programs

(* ---------------------------------------------------------------- objects *)

let methods : (string, int) Hashtbl.t = Hashtbl.create 100
let variables : (string, int) Hashtbl.t = Hashtbl.create 10

(** Gives names numbers so that the names of a group differ. *)
let color table groups =
  let count = Hashtbl.create 100 in
  List.iter (List.iter (fun n -> Hashtbl.replace count n (1 + try Hashtbl.find count n with Not_found -> 0))) groups;
  let names = List.sort (fun (a, n) (b, m) -> compare (m, a) (n, b)) (Hashtbl.fold (fun n k l -> (n, k) :: l) count []) in
  List.iter
    (fun (n, _) ->
      let taken = List.concat_map (fun g -> if List.mem n g then List.filter_map (Hashtbl.find_opt table) g else []) groups in
      let rec free k = if List.mem k taken then free (k + 1) else k in
      Hashtbl.replace table n (free 0))
    names

(** The place of each method in the tables of the classes, and of each instance variable in the objects. A name has the
    same place everywhere. *)
let classes (fs : fn list) =
  let ms = ref [] and vs = ref [] in
  List.iter (fun f -> Analyze.iter_exp (fun e -> match e.d with Methods l -> ms := List.map fst l :: !ms | Object (_, l) -> vs := l :: !vs | Send (_, n, _) -> ms := [ n ] :: !ms (* it may be virtual everywhere *) | _ -> ()) f.body) fs;
  color methods (List.sort_uniq compare !ms);
  color variables (List.sort_uniq compare !vs);
  let place n = 2 + Hashtbl.find variables n in
  let size table l = List.fold_left (fun m n -> max m (1 + Hashtbl.find table n)) 0 l in
  let name n = "I." ^ Names.ident n in
  List.iter
    (fun f ->
      f.body <-
        Ir.map
          (fun e ->
            match e.d with
            | Methods l ->
                let at = List.map (fun (n, x) -> Hashtbl.find methods n, x) l in
                let xs = List.init (size methods (List.map fst l)) (fun i -> match List.assoc_opt i at with Some x -> x | None -> mk V (Const (Cint 0))) in
                let known = List.for_all (fun x -> match x.d with FnVal g -> g.free = [] | _ -> true) xs in
                if known then (List.iter (Check.excuse "are methods in a table that is a constant") xs; { e with d = Const (Cblock (0, List.map (fun x -> match x.d with FnVal g -> Cfn g | _ -> Cint 0) xs)) }) else { e with d = Block (0, "", xs) }
            | Object (m, l) -> { (Prims.app (Prims.op ~eff:Prims.allocs "object" (Printf.sprintf "vm.object(%%0, %d, sp)" (size variables l)) [ V ] V) [ m ]) with loc = e.loc; n = e.n }
            | Ivar (a, n) -> { (Prims.field ~mut:true ~name:(name n) (place n) a) with loc = e.loc; n = e.n }
            | SetIvar (a, n, b) -> { (Prims.set_field ~name:(name n) (place n) a b) with loc = e.loc; n = e.n }
            | _ -> e)
          f.body)
    fs

(* ---------------------------------------------------------------- calls of closures *)

let arity f = if f.tupled > 0 then 1 else List.length f.params

(** What closures can be: a function that waits for all its arguments, or one that got the first ones already. *)
type closure = { cf : fn; given : int; ccode : int }

let by_arity : (int, closure list) Hashtbl.t = Hashtbl.create 20

let number fs =
  let add f given =
    let n = arity f - given in
    let l = try Hashtbl.find by_arity n with Not_found -> [] in
    (* Number 0 is a function that got only some of its arguments, when it was not known which function it is. *)
    let code = ((List.length l + 1) * 256) + n in
    Hashtbl.replace by_arity n ({ cf = f; given; ccode = code } :: l);
    code
  in
  List.iter (fun f -> if f.valued then f.code <- add f 0) fs;
  List.iter
    (fun f ->
      Analyze.iter_exp
        (fun e ->
          match e.d with
          | Op ({ name = "partial"; _ }, ({ d = FnVal g; _ } | { d = Conv { d = FnVal g; _ }; _ }) :: l) when g.free = [] ->
              let k = g.fid, List.length l in
              if not (Hashtbl.mem Emit.given_codes k) then Hashtbl.replace Emit.given_codes k (add g (List.length l))
          | _ -> ())
        f.body)
    fs

let from_v r s = match r with I -> s ^ ".i()" | B -> s ^ ".b()" | F -> s ^ ".fl(vm)" | V -> s | U -> "UNIT"

(** What a closure does with its arguments. *)
let entry { cf = f; given; _ } =
  let ps =
    if f.tupled > 0 then List.mapi (fun i (p : var) -> from_v p.vrepr (Printf.sprintf "vm.f(a1, %d)" i)) f.params
    else List.concat (List.mapi (fun i (p : var) -> if p.vrepr = U then [] else [ from_v p.vrepr (if i < given then Printf.sprintf "vm.f(f, %d)" (i + 1) else Printf.sprintf "a%d" (i + 1 - given)) ]) f.params) in
  let ex = List.mapi (fun i (v : var) -> from_v v.vrepr (Printf.sprintf "vm.f(f, %d)" (i + 1))) f.free in
  let call = Printf.sprintf "%s(%s)%s" f.fname (String.concat ", " (ps @ ex @ (if f.feff.vm then [ "vm" ] else []) @ if f.feff.gc then [ "sp" ] else [])) (if f.feff.fail then "?" else "") in
  let call = match f.group with Some g -> Printf.sprintf "%s(%s, vm, sp)%s" g.finish call (if f.feff.fail then "?" else "") | None -> call in
  match f.ret with V -> call | I -> Printf.sprintf "V.int(%s)" call | B -> Printf.sprintf "V.bool(%s)" call | F -> Printf.sprintf "vm.flt(%s, sp)" call | U -> Printf.sprintf "%s; UNIT" call

let max_arity () = Hashtbl.fold (fun n _ m -> max n m) by_arity (max 8 !Emit.most)

let apply_file () =
  let b = Buffer.create 100000 in
  let p fmt = Printf.bprintf b fmt in
  let effects = "needs { Os } fails { Ex }" in
  let top = max_arity () in
  let ps n = String.concat ", " (List.init n (fun i -> Printf.sprintf "a%d: V" (i + 1))) in
  let xs a z = String.concat ", " (List.init (max 0 (z - a + 1)) (fun i -> Printf.sprintf "a%d" (a + i))) in
  p "// Calls of functions that are values. Written by the translator.\n\n";
  p "// The first word of a closure has the number of its code and, in the last 8 bits, how many arguments it takes. All functions\n// for so many arguments have the same parameters in the same order: so each of them just jumps to the next.\n";
  for n = 1 to top do
    let fs = List.rev (try Hashtbl.find by_arity n with Not_found -> []) in
    let head = Printf.sprintf "(vm: VM, f: V, %s, sp: u64) -> V %s" (ps n) effects in
    (* The code goes along where a register is left for it. *)
    let along = n <= 2 in
    let choose = if along then Printf.sprintf "(vm: VM, f: V, %s, sp: u64, code: u64) -> V %s" (ps n) effects else head in
    let code = if along then "code" else "vm.info(f)" and pass = if along then ", code" else "" in
    let call_it = Printf.sprintf "    let code = vm.info(f)\n    if (code & 255) == %d { return vm.call%d(f, %s, sp%s)? }\n" n n (xs 1 n) pass in
    p "\n/// Applies a function to %d argument%s.\n" n (if n = 1 then "" else "s");
    p "pub fn VM.apply%d%s {\n" n head;
    p "    if vm.must_ask(sp) { return vm.asked%d(f, %s, sp)? }\n" n (xs 1 n);
    p "%s    vm.other%d(f, %s, sp)?\n}\n" call_it n (xs 1 n);
    p "/// The same after a look at the stack, and after signals and finalizers had their turn.\n";
    p "@cold @overflow(wrap) fn VM.asked%d%s {\n" n head;
    p "    vm.root(sp, f)\n%s    vm.run_pending(sp + %d)?\n" (String.concat "" (List.init n (fun i -> Printf.sprintf "    vm.root(sp + %d, a%d)\n" (i + 1) (i + 1)))) (n + 1);
    p "%s    vm.other%d(f, %s, sp)?\n}\n" call_it n (xs 1 n);
    p "/// The same for a function that takes more arguments, or fewer.\n";
    p "@overflow(wrap) fn VM.other%d%s {\n" n head;
    (* The type checker does not let this happen, and a mistake in the translation would go on without a sound. *)
    p "    if f.is_int() || vm.tag(f) != TAG_CLOSURE { return V.trap(\"a call of something that is no function\") }\n";
    if n > 1 then begin
      p "    let takes = vm.info(f) & 255\n";
      p "    if takes > %d { return vm.partial(f, [%s], sp) }\n" n (xs 1 n);
      for k = 1 to n - 1 do
        (* Too many: the result takes the rest. *)
        p "    %s{\n" (if k = n - 1 then "" else Printf.sprintf "if takes == %d " k);
        for j = k + 1 to n do p "        vm.root(sp + %d, a%d)\n" (j - k - 1) j done;
        p "        let g = vm.call%d(f, %s, sp + %d%s)?\n" k (xs 1 k) (n - k) (if k <= 2 then ", vm.info(f)" else "");
        p "        return vm.apply%d(g, %s, sp)?\n" (n - k) (xs (k + 1) n);
        p "    }\n"
      done
    end
    else p "    vm.partial(f, [a1], sp)\n";
    p "}\n";
    p "/// Finds the code of a function that takes %d argument%s.\n" n (if n = 1 then "" else "s");
    let case (c : closure) = Printf.sprintf "%d => return vm.c%d_%d(f, %s, sp)?" (c.ccode / 256) n (c.ccode / 256) (xs 1 n) in
    let zero = Printf.sprintf "0 => return vm.resume%d(f, %s, sp)?" n (xs 1 n) in
    let wrong = Printf.sprintf "        _ => return vm.wrong%d(f, %s, sp)?\n    }\n}\n" n (xs 1 n) in
    let choice name l = p "%s%s {\n    match %s >> 8 {\n" name choose code; List.iter (fun s -> p "        %s\n" s) l; p "%s" wrong in
    (* The compiler takes long for a function with thousands of cases. *)
    let groups = (List.length fs / 128) + 1 in
    if groups = 1 then choice (Printf.sprintf "pub fn VM.call%d" n) (zero :: List.map case fs)
    else begin
      p "pub fn VM.call%d%s {\n    match %s >> 15 {\n" n choose code;
      for g = 0 to groups - 1 do p "        %d => return vm.call%d_%d(f, %s, sp%s)?\n" g n g (xs 1 n) pass done;
      p "%s" wrong;
      for g = 0 to groups - 1 do
        choice (Printf.sprintf "fn VM.call%d_%d" n g) ((if g = 0 then [ zero ] else []) @ List.filter_map (fun (c : closure) -> if c.ccode / 256 / 128 = g then Some (case c) else None) fs)
      done
    end;
    p "@cold fn VM.wrong%d%s { V.trap(\"code of a closure\") }\n" n head;
    p "/// Goes on with a function that got its first arguments before.\n";
    p "pub fn VM.resume%d%s {\n" n head;
    p "    let g = vm.f(f, 1)\n    match vm.size(f) - 2 {\n";
    for m = 1 to top - n do
      let old = String.concat ", " (List.init m (fun i -> Printf.sprintf "vm.f(f, %d)" (i + 2))) in
      p "        %d => return vm.call%d(g, %s, %s, sp%s)?\n" m (m + n) old (xs 1 n) (if m + n <= 2 then ", vm.info(g)" else "")
    done;
    p "        _ => V.trap(\"arguments of a closure\")\n    }\n}\n";
    List.iter (fun (c : closure) -> p "@inline(never) fn VM.c%d_%d%s { %s }\n" n (c.ccode / 256) head (entry c)) fs
  done;
  for n = 0 to min 7 (top - 1) do
    p "/// Calls a method.\n";
    p "pub fn VM.send%d(vm: VM, o: V, m: u64%s, sp: u64) -> V %s { vm.apply%d(vm.f(vm.f(o, 0), m), o%s, sp)? }\n" n (if n = 0 then "" else ", " ^ ps n) effects (n + 1) (if n = 0 then "" else ", " ^ xs 1 n)
  done;
  Buffer.contents b

(* ---------------------------------------------------------------- files *)

let comment_lines text =
  (* The text between the marks of a comment, as lines. *)
  let l = String.split_on_char '\n' text in
  let trim_right s = let n = ref (String.length s) in while !n > 0 && (s.[!n - 1] = ' ' || s.[!n - 1] = '\t' || s.[!n - 1] = '\r') do decr n done; String.sub s 0 !n in
  let l = List.map trim_right l in
  let expand s = String.concat "    " (String.split_on_char '\t' s) in
  let l = List.map expand l in
  let indent s = let n = String.length s in let rec go i = if i < n && s.[i] = ' ' then go (i + 1) else i in if go 0 = n then 1000 else go 0 in
  match l with
  | [] -> []
  | first :: rest ->
      let first = if String.length first > 0 && first.[0] = '*' && not (String.length first > 1 && first.[1] = '*') then String.sub first 1 (String.length first - 1) else first in
      let d = List.fold_left (fun m s -> min m (indent s)) 1000 rest in
      let rest = List.map (fun s -> if String.length s > d then String.sub s d (String.length s - d) else "") rest in
      let first = String.trim first in
      let l = (if first = "" then [] else [ first ]) @ rest in
      let rec drop = function "" :: l -> drop l | l -> l in
      List.rev (drop (List.rev (drop l)))

let write_file path s =
  let old = try Some (Load.read_file path) with _ -> None in
  if old <> Some s then begin
    let rec mkdir d = if not (Sys.file_exists d) then (mkdir (Filename.dirname d); Sys.mkdir d 0o755) in
    mkdir (Filename.dirname path);
    Out_channel.with_open_bin path (fun oc -> output_string oc s)
  end

let written : (string, unit) Hashtbl.t = Hashtbl.create 100

let unit_file dir u =
  let src = u.src in
  let b = Buffer.create 10000 in
  Emit.unit_ref := src.Load.uname;
  let n = Array.length src.Load.comments in
  let start (l : Location.t) = l.loc_start.Lexing.pos_cnum and stop (l : Location.t) = l.loc_end.Lexing.pos_cnum in
  let put ind (s, _) =
    let pad = String.make (4 * ind) ' ' in
    List.iter (fun l -> Buffer.add_string b (if l = "" then pad ^ "//\n" else pad ^ "// " ^ l ^ "\n")) (comment_lines s)
  in
  let put_to buf ind c = let old = Buffer.contents b in Buffer.clear b; put ind c; Buffer.add_string buf (Buffer.contents b); Buffer.clear b; Buffer.add_string b old in
  ignore put_to;
  (* Comments between two places that nobody wrote yet. *)
  let take from until k =
    for i = 0 to n - 1 do
      let _, l = src.Load.comments.(i) in
      if (not src.Load.taken.(i)) && start l >= from && stop l <= until then begin
        src.Load.taken.(i) <- true;
        k src.Load.comments.(i)
      end
    done
  in
  Buffer.add_string b (if src.Load.space = "" then "" else "namespace " ^ src.Load.space ^ "\n\n");
  Buffer.add_string b ("// Translated from " ^ src.Load.origin ^ "\n");
  let blank = ref true in
  let sep () = Buffer.add_char b '\n'; blank := true in
  let func ?(public = true) f =
    let from = start f.floc and until = stop f.floc in
    let flush (c : Emit.c) (l : Location.t) =
      if l != Location.none && f.floc != Location.none && start l >= from then
        take from (start l) (fun (s, _) ->
            let pad = String.make (4 * c.Emit.ind) ' ' in
            List.iter (fun l -> Buffer.add_string c.Emit.buf (if l = "" then pad ^ "//\n" else pad ^ "// " ^ l ^ "\n")) (comment_lines s))
    in
    let t = Check.arrive (Emit.func ~space:src.Load.space ~flush ~public f) in
    (* What stands behind the last expression. *)
    let rest = Buffer.create 10 in
    if f.floc != Location.none then
      take from until (fun (s, _) -> List.iter (fun l -> Buffer.add_string rest (if l = "" then "    //\n" else "    // " ^ l ^ "\n")) (comment_lines s));
    let t = if Buffer.length rest = 0 then t else String.sub t 0 (String.length t - 2) ^ Buffer.contents rest ^ "}\n" in
    Buffer.add_string b t;
    match f.group with
    | Some g when List.for_all (fun (h : fn) -> h == f || start h.floc < from || (start h.floc = from && h.fid < f.fid)) g.members -> sep (); Buffer.add_string b (Emit.finish_text ~space:src.Load.space g)
    | _ -> ()
  in
  let pos = ref 0 in
  (* The head of the file, which names the authors. *)
  let first = List.fold_left (fun m (e : entry) -> if e.at == Location.none then m else min m (start e.at)) max_int u.entries in
  (match src.Load.comments with
  | [||] -> ()
  | c when stop (snd c.(0)) < first -> src.Load.taken.(0) <- true; sep (); put 0 c.(0)
  | _ -> ());
  List.iter
    (fun (e : entry) ->
      let live = List.filter (fun f -> f.live) e.fns in
      let shown = match e.item with Function f -> f.live || live <> [] | Global _ | Effect _ | Exn _ -> live <> [] | Constant _ | Lines _ | Slots _ -> true in
      let real = e.at != Location.none && start e.at >= !pos in
      (* Comments that stand before it. *)
      if shown || not src.Load.library then begin
        if real then begin
          let any = ref false in
          let from = !pos in
          take from (start e.at) (fun c -> if not !any then sep (); any := true; put 0 c);
          if not !any then sep ()
        end;
        (match e.item with
        | Lines l ->
            let text = try String.sub src.Load.text (start e.at) (stop e.at - start e.at) with Invalid_argument _ -> "" in
            if text <> "" then begin
              take (start e.at) (stop e.at) ignore;
              List.iter (fun s -> Buffer.add_string b (if s = "" then "//\n" else "// " ^ s ^ "\n")) (comment_lines text)
            end;
            List.iter (fun s -> Buffer.add_string b (s ^ "\n")) l
        | _ -> ());
        List.iter (fun f -> func f) live;
        match e.item with
        | Function f when f.live ->
            if f.ftype <> "" then Buffer.add_string b (Printf.sprintf "// %s : %s\n" (Emit.last_part f.fname) f.ftype);
            func f
        | Global (g, _) when live <> [] -> Buffer.add_string b (Printf.sprintf "@inline(always) pub fn %s(vm: VM) -> V { vm.global(%d) }\n" g.gname g.gslot)
        | Slots l -> List.iter (fun g -> Buffer.add_string b (Printf.sprintf "@inline(always) pub fn %s(vm: VM) -> V { vm.global(%d) }\n" g.gname g.gslot)) l
        | Constant (n, x) ->
            let c = Emit.nowhere () in
            Buffer.add_string b (Check.arrive @@ Printf.sprintf "pub const %s: %s = %s\n" n (Emit.type_name x.r) (match x.d with Const k when x.r = V -> Printf.sprintf "V { v: %s }" (Data.value src.Load.uname k) | _ -> fst (Emit.value c x.r x)));
            (match x.d with Const k -> Buffer.add_string b (Printf.sprintf "// %s\n" (Emit.const_text k)) | _ -> ())
        | Exn d when live <> [] -> Buffer.add_string b (Printf.sprintf "pub const %s: V = V { v: %s }\n" d.xname (Data.value src.Load.uname (Cexn d)))
        | _ -> ()
      end;
      if real then pos := max !pos (start e.at))
    u.entries;
  take !pos max_int (fun c -> sep (); put 0 c);
  (* What runs when the program starts. *)
  let l = List.filter (fun f -> f.live) u.start in
  if l <> [] then begin
    let e = List.fold_left (fun x f -> join x f.feff) pure l in
    let taken = List.map (fun f -> f.fname) (functions u @ u.start) in
    let rec free n = if List.mem n taken || Hashtbl.mem Lower.names n then free (n ^ "_") else n in
    u.start_name <- free ((if src.Load.space = "" then "" else src.Load.space ^ ".") ^ src.Load.short ^ ".start");
    sep ();
    Buffer.add_string b "// What runs when the program starts, in order.\n";
    Buffer.add_string b
      (Printf.sprintf "pub fn %s(vm: VM, sp: u64)%s%s {\n" u.start_name (if e.os then " needs { Os }" else "") (if e.fail then " fails { Ex }" else ""));
    List.iter
      (fun f -> Buffer.add_string b (Printf.sprintf "    %s(%s)%s\n" f.fname (String.concat ", " ((if f.feff.vm then [ "vm" ] else []) @ if f.feff.gc then [ "sp" ] else [])) (if f.feff.fail then "?" else "")))
      l;
    Buffer.add_string b "}\n"
  end;
  ignore blank;
  let path = Filename.concat dir src.Load.out in
  Hashtbl.replace written path ();
  write_file path (Names.without_space src.Load.space (Buffer.contents b))
