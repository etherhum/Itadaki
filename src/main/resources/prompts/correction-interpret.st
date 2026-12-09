Une application de nutrition a analysé la photo d'un repas. L'utilisateur la corrige.

Analyse actuelle :
{current}

Message de l'utilisateur :
« {feedback} »

Transforme ce message en correction structurée :
- replacements : ce que l'analyse a confondu (from = nom tel qu'il apparaît dans l'analyse, to = ce que c'est vraiment) ;
- added : ingrédients oubliés ; removed : ingrédients absents de l'assiette ;
- portions : corrections de quantités ;
- dishName : le vrai nom du plat s'il est donné ou évident (ex. « c'est un kebab ») ;
- understood : une phrase courte qui reformule la correction, adressée à l'utilisateur (« Compris : … »).
N'invente rien : laisse les listes vides et les champs texte vides si le message ne dit rien sur le sujet.
