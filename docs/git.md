# Subir el proyecto a GitHub sin el `.env`, paso a paso

Git guarda la historia de los cambios del proyecto. GitHub es un sitio donde se guarda una copia de esa historia en internet.

La regla más importante: **el `.env` nunca se sube**, porque tiene las claves reales de la base y del administrador. Lo que lo impide es el archivo `.gitignore`.

Todos los comandos se escriben dentro de la carpeta del proyecto:

```bash
cd ~/Documentos/proyectos/padel
```

---

## Parte 1 · Preparar el repositorio en tu computadora

### Paso 1.1 · Decirle a Git quién sos (solo una vez por computadora)

```bash
git config --global user.name                 # si muestra tu nombre, ya está
git config --global user.name "Tu Nombre"     # si no, configuralo
git config --global user.email "tu@email.com"
```
Ese nombre y email aparecen en cada cambio que guardes.

### Paso 1.2 · Revisar el `.gitignore`

```bash
cat .gitignore
```
Tiene que incluir estas líneas:

```
target/          # lo que genera Maven al compilar
.env             # las claves
.env.*           # cualquier variante (.env.local, .env.produccion…)
!.env.example    # excepción: la plantilla SIN claves sí se sube
*.sql.gz         # respaldos de la base (tienen datos personales)
respaldo-*.sql
```
El `!` significa "esto sí, aunque coincida con la regla de arriba".

### Paso 1.3 · Crear el repositorio

```bash
git init -b main
```
Crea la carpeta oculta `.git`, donde Git guarda la historia, y llama `main` a la rama principal.

### Paso 1.4 · Elegir qué archivos guardar

```bash
git add -A        # prepara TODOS los archivos, salvo los del .gitignore
git status        # muestra la lista de lo preparado
```

### Paso 1.5 · ⚠️ Controlar que el `.env` NO esté

```bash
git status --short | grep .env
```
Tiene que mostrar **solo** `.env.example`. Si aparece `.env` solo, **pará**: el `.gitignore` está mal. Sacalo de la lista con `git rm --cached .env` y corregí el `.gitignore`.

Controlá también que no se cuele ninguna clave real. Este comando busca tu clave de admin en los archivos preparados:

```bash
git grep --cached -F "$(grep '^ADMIN_PASSWORD=' .env | cut -d= -f2-)" || echo "OK: la clave no aparece"
```

### Paso 1.6 · Guardar la primera versión (commit)

```bash
git commit -m "Primera versión del sistema del club de pádel"
git log --oneline       # muestra la historia: ya hay 1 commit
```
Un *commit* es una "foto" del proyecto en ese momento. Siempre podés volver a una foto anterior.

---

## Parte 2 · Crear el repositorio en GitHub

1. Entrá a <https://github.com> con tu cuenta.
2. Arriba a la derecha: **+ → New repository**.
3. Completá:
   - **Repository name:** `club-padel`;
   - **Private** (privado): solo vos y quienes invites lo ven. Para un proyecto de un cliente, siempre privado;
   - **No** marques "Add a README", ".gitignore" ni "license": ya los tenés, y si GitHub los crea, la primera subida choca.
4. **Create repository**. GitHub muestra la dirección del repositorio, por ejemplo `https://github.com/TU-USUARIO/club-padel.git`. Copiala.

---

## Parte 3 · Subir el proyecto

### Paso 3.1 · Conectar tu repositorio con el de GitHub (una sola vez)

```bash
git remote add origin https://github.com/TU-USUARIO/club-padel.git
git remote -v           # comprobá que quedó bien escrita
```
`origin` es el nombre que se le da, por costumbre, a la copia de GitHub.

### Paso 3.2 · Subir

```bash
git push -u origin main
```
- `push` = subir los commits.
- `-u` = "recordá que mi `main` va con el `main` de GitHub". La próxima vez alcanza con `git push`.

**Si pide usuario y contraseña:** GitHub **no acepta tu contraseña** para esto. Hay que usar un *token*:
1. En GitHub: tu foto → **Settings → Developer settings → Personal access tokens → Fine-grained tokens → Generate new token**.
2. Dale acceso solo al repositorio `club-padel`, con permiso **Contents: Read and write**, y una fecha de vencimiento.
3. Copiá el token y pegalo cuando Git pida la contraseña.

Tu computadora tiene `credential.helper store`: Git guarda el token en `~/.git-credentials` **en texto plano**. Es cómodo, pero no compartas ese archivo.

### Paso 3.3 · Comprobar en GitHub

Recargá la página del repositorio. Tienen que estar `src/`, `docs/`, `README.md`… y **no** tiene que estar `.env`.

---

## Parte 4 · Una rama para hacer pruebas

Una **rama** es una línea de trabajo aparte. Lo que hagas en ella no toca `main` hasta que decidas juntarlo. Así `main` siempre queda en un estado que funciona.

### Paso 4.1 · Crear la rama y pasarte a ella

```bash
git switch -c pruebas       # crea la rama "pruebas" y te pasa a ella
git branch                  # la que tiene * es la rama donde estás
```

### Paso 4.2 · Subirla a GitHub

```bash
git push -u origin pruebas
```

### Paso 4.3 · Trabajar en la rama

Cada vez que termines una parte (por ejemplo, un arreglo de la agenda):

```bash
git status                            # qué cambió
git add -A
git commit -m "Agenda: explicar en una frase qué cambiaste"
git push                              # lo sube a la rama pruebas de GitHub
```
Conviene hacer commits chicos, uno por cada cosa. Así, si algo se rompe, es fácil encontrar qué fue.

### Paso 4.4 · Moverte entre ramas

```bash
git switch main       # volvés a la versión estable
git switch pruebas    # volvés a tus pruebas
```
Guardá (commit) antes de cambiar de rama: si no, Git puede no dejarte, o arrastrar los cambios a la otra rama.

### Paso 4.5 · Cuando las pruebas estén bien: juntarlas con `main`

La forma recomendada es en GitHub, con un **Pull Request**: **Pull requests → New pull request**, base `main` ← compare `pruebas`. Ahí ves todos los cambios antes de juntarlos, y después tocás **Merge**.

---

## Si alguna vez subís el `.env` por error

1. Sacalo del repositorio (el archivo queda en tu PC):

   ```bash
   git rm --cached .env
   git commit -m "Quitar .env del repositorio"
   git push
   ```
2. **Cambiá todas las claves que tenía** (`DB_PASSWORD`, `ADMIN_PASSWORD`). Aunque lo borres, **sigue en la historia** de Git, y cualquiera con acceso al repositorio puede verlo en los commits anteriores.

---

## Resumen de todos los días

```bash
git status                     # ¿qué cambió?
git add -A                     # preparar
git commit -m "Qué hice"       # guardar una foto
git push                       # subir a GitHub
git switch main / pruebas      # cambiar de rama
git log --oneline              # ver la historia
```
