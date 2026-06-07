CREATE TABLE `users` (
  `id` int NOT NULL AUTO_INCREMENT,
  `username` varchar(255) DEFAULT NULL,
  `firstname` varchar(255) DEFAULT NULL,
  `lastname` varchar(255) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb3;

CREATE TABLE `xgroups` (
  `id` int NOT NULL AUTO_INCREMENT,
  `name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb3;

CREATE TABLE `usergroups` (
  `userid` int DEFAULT NULL,
  `groupid` int DEFAULT NULL,
  KEY `fk_usegroupss_users` (`userid`),
  KEY `fk_usegroupss_xgroups` (`groupid`),
  CONSTRAINT `fk_usegroupss_users` FOREIGN KEY (`userid`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_usegroupss_xgroups` FOREIGN KEY (`groupid`) REFERENCES `xgroups` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb3;