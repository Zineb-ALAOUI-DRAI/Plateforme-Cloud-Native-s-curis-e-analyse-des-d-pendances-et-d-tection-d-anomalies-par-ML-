# Ecouteur local pour DEMONTRER Log4Shell (lab isole).
# Il n'execute AUCUN code : il observe seulement la connexion JNDI de Log4j => preuve du lookup.
import socket
from datetime import datetime

HOST, PORT = "0.0.0.0", 1389

s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind((HOST, PORT))
s.listen(5)
print(f"[*] Ecoute sur {HOST}:{PORT} - en attente du lookup JNDI de Log4j (Ctrl+C pour arreter)")

while True:
    conn, addr = s.accept()
    print(f"\n[!!!] {datetime.now():%H:%M:%S}  LOG4SHELL : lookup JNDI recu depuis {addr[0]}:{addr[1]}")
    print("      => La faille CVE-2021-44228 est bien declenchee par l'application.")
    try:
        data = conn.recv(256)
        if data:
            print("      Octets recus (debut requete LDAP) :", data[:32].hex())
    except Exception:
        pass
    conn.close()