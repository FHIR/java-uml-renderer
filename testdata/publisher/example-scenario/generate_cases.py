#!/usr/bin/env python3
# Regenerates the case.puml files in this folder: a hand-written Python model of the output of
# ExampleScenarioRenderer.toPlantUml (org.hl7.fhir.core, Apache-2.0, HL7), following its logic
# (prefix numbering, actor-key escaping, activation tracking, creole links, CRLF line endings).
# Usage: python3 generate_cases.py <this folder>. Run tools/oracle/run publisher afterwards.
import os, re, sys
OUT = sys.argv[1]
def esc(k): return re.sub(r'[^A-Za-z0-9@.]', '_', k)
def creol(t, u, f=None):
    return "[[" + u + ("{" + f + "}" if f is not None else "") + " " + t + "]]"
def A(key, typ, title, desc): return dict(key=key, type=typ, title=title, desc=desc)
def op(i, r, title, desc, ia=False, ra=False, req=None, resp=None, pause=False):
    return dict(op=dict(i=i, r=r, title=title, desc=desc, ia=ia, ra=ra, req=req, resp=resp), pause=pause)
def sub(p, pause=False): return dict(process=p, pause=pause)
def P(title, desc, *steps): return dict(title=title, desc=desc, steps=list(steps))

def prefixes(procs):
    pre = {}; n = [1]
    def nxt():
        v = "node%d" % n[0]; n[0] += 1; return v
    def steps(ss):
        for s in ss: pre[id(s)] = nxt()
        for s in ss:
            if 'process' in s:
                pre[id(s['process'])] = nxt(); steps(s['process']['steps'])
    for p in procs: pre[id(p)] = nxt()
    for p in procs: steps(p['steps'])
    return pre

def inst(ref):  # (instance, version|None)
    return "#i_" + ref[0] + ("v_" + ref[1] if ref[1] else "")

def render(sc):
    pre = prefixes(sc['processes']); keys = {a['key']: esc(a['key']) for a in sc['actors']}
    s = "@startuml\r\nTitle " + sc['title'] + "\r\n\r\n"
    for a in sc['actors']:
        s += ("actor" if a['type'] == 'person' else "participant") + ' "' + creol(a['title'], "#a_" + a['key'], a['desc']) + '" as ' + keys[a['key']] + "\r\n"
    s += "\r\n"
    def proc(p):
        o = "group " + p['title'] + " " + creol("details", "#" + pre[id(p)], p['desc']) + "\r\n"
        act = {a['key']: False for a in sc['actors']}
        for st in p['steps']:
            if 'process' in st: o += proc(st['process'])
            else: o += oper(st, act)
            if st['pause']: o += "... time passes ...\n"
        return o + "end\r\n\r\n"
    def oper(st, act):
        o = st['op']; out = ""
        def pa(k, a):
            return "activate " + keys[k] + "\r\n" if a and not act.get(k) else ""
        def pd(k, a):
            r = ""
            if k in act:
                if not a and act[k]: r = "deactivate " + keys[k] + "\r\n"
                act[k] = a
            return r
        out += pa(o['i'], o['ia']) + pa(o['r'], o['ra'])
        out += keys[o['i']] + " -> " + keys[o['r']] + ": " + creol(o['title'], "#" + pre[id(st)], o['desc'])
        out += (" (" + creol("payload", inst(o['req'])) + ")\r\n") if o['req'] else "\r\n"
        if o['resp']:
            out += "activate " + keys[o['r']] + "\r\n" + keys[o['r']] + " --> " + keys[o['i']] + ": " + creol("response", "#" + pre[id(st)], o['desc']) + " (" + creol("payload", inst(o['resp'])) + ")\r\ndeactivate " + keys[o['r']] + "\r\n"
        out += pd(o['i'], o['ia']) + pd(o['r'], o['ra'])
        return out
    for p in sc['processes']: s += proc(p)
    return s + "@enduml"

C = []
def case(name, title, actors, processes): C.append((name, dict(title=title, actors=actors, processes=processes)))
nurse = A("Nurse","person","Nurse","The Nurse")
tab = A("MAP","system","Nurse's Tablet","The entity that receives the Administration Requests to show the nurse to perform them")
ehr = A("EHR","system","EHR","Electronic health record system")
case("minimal-two-actors","Minimal Exchange",[nurse,tab],[P("Exchange","One request",op("Nurse","MAP","Ask","Nurse asks the tablet",req=("r1",None)))])
case("request-response","Request and Response",[A("Client","system","Client","Requesting client"),A("Server","system","Server","Responding server")],
 [P("Read","Read a resource",op("Client","Server","GET Patient","Client reads a patient",req=("q1",None),resp=("p1",None)))])
case("person-and-systems","Medication Administration",[nurse,tab,ehr],
 [P("Get plan","Fetch planned administrations",op("MAP","EHR","Query requests","Tablet queries the EHR",req=("iherx001",None),resp=("iherx001","iherx001v1")),
    op("Nurse","MAP","View requests","Nurse views the list")),
  P("Record","Record administrations",op("Nurse","MAP","Record dose","Nurse records the dose",req=("adm1",None)),op("MAP","EHR","Upload record","Tablet uploads the record",req=("adm1",None),resp=("ack1",None)))])
case("activation-initiator","Activated Initiator",[A("A","system","Alpha","First system"),A("B","system","Beta","Second system")],
 [P("Session","A stays active across steps",op("A","B","Open","Alpha opens",ia=True,req=("s1",None)),op("A","B","Work","Alpha works",ia=True,req=("s2",None)),op("A","B","Close","Alpha closes",ia=False,req=("s3",None)))])
case("activation-receiver","Activated Receiver",[A("A","system","Alpha","First system"),A("B","system","Beta","Second system")],
 [P("Lock","B is active while locked",op("A","B","Lock","Alpha locks beta",ra=True,req=("l1",None),resp=("l2",None)),op("A","B","Unlock","Alpha unlocks beta",ra=False,req=("u1",None),resp=("u2",None)))])
case("pause-steps","Pauses",[nurse,tab],
 [P("Wait","Steps with pauses",op("Nurse","MAP","Start","Begin",req=("a",None),pause=True),op("MAP","Nurse","Remind","Reminder",req=("b",None),pause=True),op("Nurse","MAP","Done","Finish",req=("c",None)))])
case("nested-process","Nested Process",[nurse,tab,ehr],
 [P("Outer","Outer process",op("Nurse","MAP","Begin","Start work",req=("o1",None)),
    sub(P("Inner","Inner process",op("MAP","EHR","Sync","Synchronise",req=("i1",None),resp=("i2",None)))),
    op("MAP","Nurse","Finish","Work finished",req=("o2",None)))])
case("multiple-processes","Three Processes",[A("P","person","Patient","The patient"),A("D","person","Doctor","The doctor"),ehr],
 [P("Register","Registration",op("P","EHR","Register","Patient registers",req=("reg",None))),
  P("Consult","Consultation",op("P","D","Describe","Patient describes symptoms"),op("D","EHR","Order","Doctor orders tests",req=("ord",None),resp=("res",None))),
  P("Discharge","Discharge",op("D","P","Advise","Doctor advises",req=("adv",None)))])
case("key-escaping","Actor Key Escaping",[A("Lab-System","system","Lab System","Laboratory system"),A("Order Placer","system","Order Placer","Places orders"),A("Dr.Who@x","person","Dr Who","A doctor")],
 [P("Order","Placing an order",op("Dr.Who@x","Order Placer","Place","Doctor places order",req=("o-1",None)),op("Order Placer","Lab-System","Forward","Order forwarded",req=("o-1","v-2"),resp=("rep-1",None)))])
case("versioned-instances","Versioned Instances",[A("S","system","Source","Source system"),A("T","system","Target","Target system")],
 [P("Update","Send versions",op("S","T","Send v1","First version",req=("doc","doc-v1")),op("S","T","Send v2","Second version",req=("doc","doc-v2"),resp=("ack",None)))])
case("all-person-actors","People Only",[A("A","person","Alice","Alice"),A("B","person","Bob","Bob"),A("C","person","Carol","Carol")],
 [P("Chat","Conversation",op("A","B","Hello","Alice greets Bob",req=("m1",None)),op("B","C","Relay","Bob tells Carol",req=("m2",None)),op("C","A","Reply","Carol answers Alice",req=("m3",None),resp=("m4",None)))])
case("long-titles","Long Labels",[A("Sender","system","Sending Application With a Long Name","A sender whose title is long enough to widen the lifeline header"),A("Receiver","system","Receiving Application With a Long Name","A receiver with a long title")],
 [P("Long exchange (with parentheses, commas)","Description, with commas; and (parentheses)",op("Sender","Receiver","Submit a rather long message title, including commas","Submit message",req=("big",None),resp=("bigack",None)))])
for name, sc in C:
    d = os.path.join(OUT, name); os.makedirs(d, exist_ok=True)
    open(os.path.join(d, "case.puml"), "w", newline="").write(render(sc))
print(len(C))
