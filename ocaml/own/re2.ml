(* Regular expressions as the library RE2 has them, in place of the package re2: only the functions that the language
   server calls. The syntax covers characters and their escapes, the dot, classes in brackets without names, groups,
   alternatives, the anchors of the text, and the greedy operators; anything else is refused. *)

module Options = struct
  module Encoding = struct
    type t = Latin1 | Utf8
  end

  type t = {
    case_sensitive : bool;
    dot_nl : bool;
    encoding : Encoding.t;
    literal : bool;
    log_errors : bool;
    longest_match : bool;
    max_mem : int;
    never_capture : bool;
    never_nl : bool;
    one_line : bool;
    perl_classes : bool;
    posix_syntax : bool;
    word_boundary : bool;
  }

  let default =
    {
      case_sensitive = true;
      dot_nl = false;
      encoding = Encoding.Utf8;
      literal = false;
      log_errors = false;
      longest_match = false;
      max_mem = 8 lsl 20;
      never_capture = false;
      never_nl = false;
      one_line = false;
      perl_classes = false;
      posix_syntax = false;
      word_boundary = false;
    }
end

exception Regex_compile_failed of string
exception Regex_match_failed of string

type node =
  | Set of bool * (int * int) list  (** one character out of these ranges, or none of them *)
  | Group of int * node list list
  | Repeat of node * int * int  (** at least so often, and at most *)
  | Begin
  | End

type t = { pattern : string; groups : int; alternatives : node list list }

(** The character at a place and the place behind it, -1 if the bytes there are not UTF-8. *)
let decode s i =
  let n = String.length s in
  let c = Char.code s.[i] in
  let more k = if i + k < n && Char.code s.[i + k] land 0xc0 = 0x80 then Char.code s.[i + k] land 0x3f else -1 in
  if c < 0x80 then (c, i + 1)
  else if c < 0xc2 then (-1, i)
  else if c < 0xe0 then
    let a = more 1 in
    if a < 0 then (-1, i) else (((c land 0x1f) lsl 6) lor a, i + 2)
  else if c < 0xf0 then
    let a = more 1 in
    let b = if a < 0 then -1 else more 2 in
    let r = ((c land 0xf) lsl 12) lor (a lsl 6) lor b in
    if b < 0 || r < 0x800 then (-1, i) else (r, i + 3)
  else if c < 0xf5 then
    let a = more 1 in
    let b = if a < 0 then -1 else more 2 in
    let d = if b < 0 then -1 else more 3 in
    let r = ((c land 7) lsl 18) lor (a lsl 12) lor (b lsl 6) lor d in
    if d < 0 || r < 0x10000 || r > 0x10ffff then (-1, i) else (r, i + 4)
  else (-1, i)

let compile (o : Options.t) p =
  let fail what = raise (Regex_compile_failed (what ^ ": " ^ p)) in
  if { o with dot_nl = false } <> Options.default then fail "options that this port does not have";
  let n = String.length p in
  let at = ref 0 in
  let groups = ref 0 in
  let next () =
    if !at >= n then fail "missing characters";
    let c, i = decode p !at in
    if c < 0 then fail "invalid UTF-8";
    at := i;
    c
  in
  let peek c = !at < n && p.[!at] = c in
  let escape () =
    match Char.chr (next () land 255) with
    | 'n' -> 10 | 't' -> 9 | 'r' -> 13 | 'f' -> 12 | 'v' -> 11 | 'a' -> 7
    | ('!' .. '/' | ':' .. '@' | '[' .. '^' | '`' | '{' .. '~') as c -> Char.code c
    | _ -> fail "escape that this port does not have"
  in
  let set () =
    let negated = peek '^' in
    if negated then incr at;
    let rec ranges l =
      if peek ']' && l <> [] then (incr at; List.rev l)
      else if peek '[' then fail "class that this port does not have"
      else begin
        let one () = match next () with 92 -> escape () | c -> c in
        let a = one () in
        if peek '-' && !at + 1 < n && p.[!at + 1] <> ']' then begin
          incr at;
          let b = one () in
          if b < a then fail "bad character class range";
          ranges ((a, b) :: l)
        end
        else ranges ((a, a) :: l)
      end
    in
    let l = ranges [] in
    Set (negated, l)
  in
  let rec alternatives () =
    let l = sequence [] in
    if peek '|' then (incr at; l :: alternatives ()) else [ l ]
  and sequence l =
    if !at >= n || peek '|' || peek ')' then List.rev l
    else
      let node =
        match next () with
        | 40 (* open parenthesis *) ->
            if peek '?' then fail "group that this port does not have";
            incr groups;
            let g = !groups in
            let a = alternatives () in
            if not (peek ')') then fail "missing closing )";
            incr at;
            Group (g, a)
        | 91 (* open bracket *) -> set ()
        | 46 (* dot *) -> Set (true, if o.dot_nl then [] else [ (10, 10) ])
        | 94 (* ^ *) -> Begin
        | 36 (* $ *) -> End
        | 92 (* backslash *) -> let c = escape () in Set (false, [ (c, c) ])
        | 42 | 43 | 63 -> fail "no argument for repetition operator"
        | c -> if c = 123 (* open brace *) then fail "repetition that this port does not have" else Set (false, [ (c, c) ])
      in
      let node =
        let times a b =
          incr at;
          if !at < n && String.contains "*+?" p.[!at] then fail "repetition that this port does not have";
          Repeat (node, a, b)
        in
        if peek '*' then times 0 max_int else if peek '+' then times 1 max_int else if peek '?' then times 0 1 else node
      in
      sequence (node :: l)
  in
  let a = alternatives () in
  if !at < n then fail "unexpected )";
  { pattern = p; groups = !groups; alternatives = a }

let create_exn ?(options = Options.default) pattern = compile options pattern

(** The place behind the character if it belongs to the set, otherwise -1. *)
let step s i negated ranges =
  if i >= String.length s then -1
  else
    let c, j = decode s i in
    if c >= 0 && List.exists (fun (a, b) -> a <= c && c <= b) ranges <> negated then j else -1

(** The first match that starts at [from], as Perl looks for it: where each group starts and ends, -1 if it is not used. *)
let match_at t s from =
  let caps = Array.make (2 * (t.groups + 1)) (-1) in
  let rec alternatives l i k = List.exists (fun nodes -> sequence nodes i k) l
  and sequence nodes i k =
    match nodes with
    | [] -> k i
    | Begin :: r -> i = 0 && sequence r i k
    | End :: r -> i = String.length s && sequence r i k
    | Set (neg, l) :: r -> let j = step s i neg l in j >= 0 && sequence r j k
    | Group (g, a) :: r ->
        let old_from = caps.(2 * g) and old_to = caps.((2 * g) + 1) in
        alternatives a i (fun j ->
            let from = caps.(2 * g) and to_ = caps.((2 * g) + 1) in
            caps.(2 * g) <- i;
            caps.((2 * g) + 1) <- j;
            sequence r j k || (caps.(2 * g) <- from; caps.((2 * g) + 1) <- to_; false))
        || (caps.(2 * g) <- old_from; caps.((2 * g) + 1) <- old_to; false)
    | Repeat (Set (neg, l), least, most) :: r ->
        (* As many as there are, then fewer. *)
        let rec up n j = if n = most then n, j else let j' = step s j neg l in if j' < 0 then n, j else up (n + 1) j' in
        let rec back j = if j > i && Char.code s.[j] land 0xc0 = 0x80 then back (j - 1) else j in
        let rec down n j = n >= least && (sequence r j k || (n > 0 && down (n - 1) (back (j - 1)))) in
        let n, j = up 0 i in
        down n j
    | Repeat (node, least, most) :: r ->
        let rec go n i = (n < most && sequence [ node ] i (fun j -> j > i && go (n + 1) j)) || (n >= least && sequence r i k) in
        go 0 i
  in
  if alternatives t.alternatives from (fun j -> caps.(0) <- from; caps.(1) <- j; true) then Some caps else None

let rec search t s from = if from > String.length s then None else match match_at t s from with Some c -> Some c | None -> search t s (from + 1)

let find_submatches t s =
  match search t s 0 with
  | Some c -> Ok (Array.init (t.groups + 1) (fun g -> if c.(2 * g) < 0 then None else Some (String.sub s c.(2 * g) (c.((2 * g) + 1) - c.(2 * g)))))
  | None -> Error (Regex_match_failed t.pattern)

(** Replaces every match. In the template, a backslash with a digit stands for what a group matched. *)
let rewrite_exn t ~template s =
  let b = Buffer.create (String.length s) in
  let n = String.length s in
  let rec go i last =
    match search t s i with
    | None -> Buffer.add_substring b s i (n - i)
    | Some c when c.(1) = c.(0) && c.(0) = last ->
        (* No empty match right behind the last one. *)
        if i < n then begin
          let k = match decode s i with -1, _ -> 1 | _, j -> j - i in
          Buffer.add_substring b s i k;
          go (i + k) (-1)
        end
    | Some c ->
        Buffer.add_substring b s i (c.(0) - i);
        let m = String.length template in
        let rec put k =
          if k < m then
            if template.[k] <> '\\' then (Buffer.add_char b template.[k]; put (k + 1))
            else if k + 1 < m && template.[k + 1] = '\\' then (Buffer.add_char b '\\'; put (k + 2))
            else begin
              let g = if k + 1 < m then Char.code template.[k + 1] - 48 else -1 in
              if g < 0 || g > t.groups then invalid_arg "Re2.rewrite_exn: template";
              if c.(2 * g) >= 0 then Buffer.add_substring b s c.(2 * g) (c.((2 * g) + 1) - c.(2 * g));
              put (k + 2)
            end
        in
        put 0;
        go c.(1) c.(1)
  in
  go 0 (-1);
  Buffer.contents b

(* The package re2 brings the libraries Core and Base with it, and Core changes how an exception is reported that nobody
   handles, see [Core] and [Base.Exn]. The names are those that [Sexplib0.Sexp_conv] registers. *)

let print_exn ppf e =
  let open Sexplib0.Sexp in
  let place name (file, line, char) = Atom (Printf.sprintf "%s %s:%d:%d" name file line char) in
  let with_text name s = List [ Atom name; Atom s ] in
  let sexp =
    match e with
    | Assert_failure p -> Some (place "Assert_failure" p)
    | Exit -> Some (Atom "Exit")
    | End_of_file -> Some (Atom "End_of_file")
    | Failure s -> Some (with_text "Failure" s)
    | Not_found -> Some (Atom "Not_found")
    | Invalid_argument s -> Some (with_text "Invalid_argument" s)
    | Match_failure p -> Some (place "Match_failure" p)
    | Sys_error s -> Some (with_text "Sys_error" s)
    | Arg.Help s -> Some (with_text "Arg.Help" s)
    | Arg.Bad s -> Some (with_text "Arg.Bad" s)
    | Lazy.Undefined -> Some (Atom "Lazy.Undefined")
    | Parsing.Parse_error -> Some (Atom "Parsing.Parse_error")
    | Queue.Empty -> Some (Atom "Queue.Empty")
    | Scanf.Scan_failure s -> Some (with_text "Scanf.Scan_failure" s)
    | Stack.Empty -> Some (Atom "Stack.Empty")
    | Sys.Break -> Some (Atom "Sys.Break")
    | _ -> None
  in
  match sexp with Some s -> pp_hum ppf s | None -> Format.pp_print_string ppf (Printexc.to_string e)

let () =
  Printexc.set_uncaught_exception_handler (fun e backtrace ->
      Format.eprintf "@[<2>Uncaught exception:@\n@\n@[%a@]@]@\n@." print_exn e;
      if Printexc.backtrace_status () then Printexc.print_raw_backtrace stderr backtrace;
      flush stderr)

(* With this variable the modules of Core tell at the end how long each of them took to start. They are not here. *)
let () =
  if Sys.getenv_opt "PPX_MODULE_TIMER" <> None then at_exit (fun () -> prerr_endline "PPX_MODULE_TIMER: the modules that the original measures are not in this program")
